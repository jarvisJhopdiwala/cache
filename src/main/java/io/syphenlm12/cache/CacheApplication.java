package io.syphenlm12.cache;

import io.syphenlm12.cache.policy.LruEvictionPolicy;
import io.syphenlm12.cache.scheduler.CacheCleaner;
import io.syphenlm12.cache.service.CacheService;
import io.syphenlm12.cache.service.CacheServiceImpl;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class CacheApplication {

  public static void main(String[] args) {
    SpringApplication.run(CacheApplication.class, args);
  }

  @Bean
  public CacheService<String, String> cacheService() {
    return new CacheServiceImpl<>(LruEvictionPolicy::new, 1, 1);
  }

  @Bean
  public CacheCleaner<String, String> cacheCleaner(CacheService<String, String> cacheService) {
    return new CacheCleaner<>(cacheService, 5000);
  }
}
