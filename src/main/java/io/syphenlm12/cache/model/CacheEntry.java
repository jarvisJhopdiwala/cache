package io.syphenlm12.cache.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@AllArgsConstructor
public class CacheEntry<V> {
  private V value;
  private Long expiryTimeInEpochMs;
}
