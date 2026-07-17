package io.syphenlm12.cache.policy;

public interface EvictionPolicy<K> {

  void onAccess(K key);

  void onInsert(K key);

  void onRemove(K key);

  K evictionCandidate();

  void clear();
}
