package io.syphenlm12.cache.service;

import io.syphenlm12.cache.model.PutRequest;
import io.syphenlm12.cache.policy.EvictionPolicy;
import java.util.function.Supplier;

public interface CacheService<K, V> {

  void put(PutRequest<K, V> putRequest);

  V get(K key);

  boolean remove(K key);

  void setEvictionPolicy(Supplier<EvictionPolicy<K>> newEvictionPolicy);

  void removeAllExpiredEntries();
}
