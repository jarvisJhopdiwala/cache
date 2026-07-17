package io.syphenlm12.cache.service;

import com.google.gson.Gson;
import io.syphenlm12.cache.model.CacheEntry;
import io.syphenlm12.cache.model.PutRequest;
import io.syphenlm12.cache.policy.EvictionPolicy;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import lock.config.type.InMemoryLockConfiguration;
import lock.exception.ErrorCode;
import lock.exception.LockAcquisitionException;
import lock.model.LockDetails;
import lock.model.LockRequest;
import lock.service.LockService;
import lock.service.impl.InMemoryLockServiceImpl;
import lombok.val;
import org.jetbrains.annotations.NotNull;

public class CacheServiceImpl<K, V> implements CacheService<K, V> {

  private static final Gson gson = new Gson();

  private static final int  LOCK_DISTRIBUTION = 1;
  private static final int  LOCK_EXPIRY_TIME  = 5;
  private static final long SLEEP_TIME_IN_MS  = 200;
  private static final int  MAX_ATTEMPTS      = 4;
  private static final long TIMEOUT_IN_MS     = 1000;

  private final int shards;
  private final int perShardCapacity;
  private final LockService[] lockService;
  private final Map<K, CacheEntry<V>>[] cache;
  private final EvictionPolicy<K>[] evictionPolicy;

  @SuppressWarnings("unchecked")
  public CacheServiceImpl(Supplier<EvictionPolicy<K>> policyFactory, int totalShards, int capacity) {
    this.shards = totalShards;
    this.perShardCapacity = capacity / shards;
    val lockConfiguration = InMemoryLockConfiguration.builder()
        .maxLocksInParallel(LOCK_DISTRIBUTION)
        .expiryTimeInSeconds(LOCK_EXPIRY_TIME)
        .maximumSize(perShardCapacity)
        .timeoutInMs(TIMEOUT_IN_MS)
        .sleepTimeInMs(SLEEP_TIME_IN_MS)
        .maxAttempts(MAX_ATTEMPTS)
        .build();
    lockService = new LockService[shards];
    this.cache = new Map[shards];
    evictionPolicy = new EvictionPolicy[shards];
    for (int i = 0; i < shards; i++) {
      cache[i] = new HashMap<>();
      lockService[i] = new InMemoryLockServiceImpl(lockConfiguration);
      evictionPolicy[i] = policyFactory.get();
    }
  }

  @Override
  public void put(@NotNull PutRequest<K, V> putRequest) {
    val ttlInSeconds = putRequest.getTtlInSeconds();
    val expiryInEpochMs = ttlInSeconds > 0 ? putRequest.getTtlInSeconds() * 1000L + System.currentTimeMillis() : 0L;
    val key = putRequest.getKey();
    val keyIndex = this.getIndex(key);
    withShardLock(keyIndex, () -> {
      boolean isNewKey = !cache[keyIndex].containsKey(key);
      if (isNewKey && cache[keyIndex].size() >= perShardCapacity) {
        evictOne(keyIndex);
      }
      if (isNewKey) {
        evictionPolicy[keyIndex].onInsert(key);
      } else {
        evictionPolicy[keyIndex].onAccess(key);
      }
      cache[keyIndex].put(key, new CacheEntry<>(putRequest.getValue(), expiryInEpochMs));
    });
  }

  @Override
  public V get(K key) {
    val keyIndex = getIndex(key);
    return withShardLock(keyIndex, () -> {
      CacheEntry<V> cacheEntry = cache[keyIndex].get(key);
      if(cacheEntry == null) {
        return null;
      }
      long expiry = cacheEntry.getExpiryTimeInEpochMs();
      if(expiry > 0 && expiry <= System.currentTimeMillis()) {
        return null;
      }
      evictionPolicy[keyIndex].onAccess(key);
      return cacheEntry.getValue();
    });
  }

  @Override
  public boolean remove(K key) {
    val keyIndex = getIndex(key);
    return withShardLock(keyIndex, () -> {
      CacheEntry<V> removedEntry = cache[keyIndex].remove(key);
      if (removedEntry == null) {
        return false;
      }
      evictionPolicy[keyIndex].onRemove(key);
      long expiry = removedEntry.getExpiryTimeInEpochMs();
      return expiry <= 0 || expiry > System.currentTimeMillis();
    });
  }

  @Override
  public void setEvictionPolicy(Supplier<EvictionPolicy<K>> newEvictionPolicy) {
    for(int i = 0; i < shards; i++) {
      int shardNo = i;
      withShardLock(shardNo, () -> {
        val shardedEvictionPolicy = newEvictionPolicy.get();
        val iterator = cache[shardNo].entrySet().iterator();
        long now = System.currentTimeMillis();
        while(iterator.hasNext()) {
          val mapEntry = iterator.next();
          val key = mapEntry.getKey();
          long expiry = mapEntry.getValue().getExpiryTimeInEpochMs();
          if(expiry > 0 && expiry <= now) {
            iterator.remove();
          } else {
            shardedEvictionPolicy.onInsert(key);
          }
        }
        evictionPolicy[shardNo] = shardedEvictionPolicy;
      });
    }
  }

  @Override
  public void removeAllExpiredEntries() {
    for(int shard = 0; shard < shards; shard++) {
      val shardNumber = shard;
      withShardLock(shard, () -> {
        System.out.println("Executing removal of all entries that are expired... in shard = " + shardNumber);
        val now = System.currentTimeMillis();
        val iterator = cache[shardNumber].entrySet().iterator();
        while(iterator.hasNext()) {
          val mapEntry = iterator.next();
          val key = mapEntry.getKey();
          long expiry = mapEntry.getValue().getExpiryTimeInEpochMs();
          if(expiry > 0 && expiry <= now) {
            iterator.remove();
            evictionPolicy[shardNumber].onRemove(key);
          }
        }
      });
    }
  }

  private String getKeyAsString(K key) {
    return gson.toJson(key);
  }

  private int getIndex(K key) {
    return getIndex(getKeyAsString(key).hashCode());
  }

  private int getIndex(int key) {
    return Math.abs(spread(key)) % shards;
  }

  private void evictOne(int keyIndex) {
    K victim = evictionPolicy[keyIndex].evictionCandidate();
    if(victim != null) {
      cache[keyIndex].remove(victim);
      evictionPolicy[keyIndex].onRemove(victim);
    }
  }

  private static int spread(int x) {
    x ^= x >>> 17;
    x *= -312814405;
    x ^= x >>> 11;
    x *= -1404298415;
    x ^= x >>> 15;
    return x;
  }

  private <T> T withShardLock(int shardIndex, Supplier<T> action) {
    val shardResource = "shard-" + shardIndex;
    LockDetails lockDetails = null;
    try {
      val optLockDetails = lockService[shardIndex].waitAndLock(LockRequest.builder().resource(shardResource).build());
      if(optLockDetails.isPresent()) {
        lockDetails = optLockDetails.get();
        return action.get();
      } else {
        throw new LockAcquisitionException(ErrorCode.LOCK_ACQUISITION_FAILED, "Timeout acquiring lock for " + shardResource);
      }
    } finally {
      if(lockDetails != null) {
        try {
          lockService[shardIndex].unlock(lockDetails);
        } catch (LockAcquisitionException e) {
          System.out.println("Unlock failed due to " + e);
        }
      }
    }
  }

  private void withShardLock(int shardIndex, Runnable action) {
    withShardLock(shardIndex, () -> {
      action.run();
      return null;
    });
  }
}
