package io.syphenlm12.cache.scheduler;

import io.syphenlm12.cache.service.CacheService;
import jakarta.annotation.PreDestroy;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class CacheCleaner<K, V> {

  private final ScheduledExecutorService executorService;

  public CacheCleaner(CacheService<K, V> cacheService, int ttlSweepIntervalInMillis) {
    executorService = Executors.newSingleThreadScheduledExecutor(r -> {
      Thread t = new Thread(r, "cache-ttl-sweeper");
      t.setDaemon(true);
      return t;
    });
    if (ttlSweepIntervalInMillis > 0) {
      executorService.scheduleAtFixedRate(() -> {
            try {
              cacheService.removeAllExpiredEntries();
            } catch (Exception e) {
              System.err.println("Cache Cleaner encounter an error: " + e.getMessage());
            }
          },
          ttlSweepIntervalInMillis, ttlSweepIntervalInMillis, TimeUnit.MILLISECONDS);
    }
  }

  @PreDestroy
  public void shutDown() {
    if (executorService != null && !executorService.isShutdown()) {
      executorService.shutdown();
    }
  }
}
