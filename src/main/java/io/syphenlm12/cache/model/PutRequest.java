package io.syphenlm12.cache.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PutRequest<K, V> {
  private K key;
  private V value;
  private int ttlInSeconds;
}
