package io.syphenlm12.cache.policy;

import java.util.HashMap;
import java.util.Map;

public class LruEvictionPolicy<K> implements EvictionPolicy<K> {

  public static class Node<K> {

    private K key;
    private Node<K> prev;
    private Node<K> next;

    Node() {
    }

    Node(K key) {
      this.key = key;
    }
  }

  private final Node<K> start;
  private final Node<K> end;
  private final Map<K, Node<K>> order;

  public LruEvictionPolicy() {
    order = new HashMap<>();
    start = new Node<>();
    end = new Node<>();
    start.next = end;
    end.prev = start;
  }

  public LruEvictionPolicy(LruEvictionPolicy<K> other) {
    this.start = other.start;
    this.end = other.end;
    this.order = other.order;
  }

  @Override
  public void onAccess(K key) {
    Node<K> node = order.get(key);
    if(node == null) {
      onInsert(key);
      return;
    }
    moveToStartNext(node);
  }

  @Override
  public void onInsert(K key) {
    Node<K> node = new Node<>(key);
    addNode(node);
    order.put(key, node);
  }

  @Override
  public void onRemove(K key) {
    var existing = order.remove(key);
    if(existing != null) {
      removeNode(existing);
    }
  }

  @Override
  public K evictionCandidate() {
    var lastNode = end.prev;
    return lastNode == start ? null : lastNode.key;
  }

  @Override
  public void clear() {
    order.clear();
    start.next = end;
    end.prev = start;
  }

  private void moveToStartNext(Node<K> node) {
    removeNode(node);
    addNode(node);
  }

  private void addNode(Node<K> node) {
    node.prev = start;
    node.next = start.next;
    start.next.prev = node;
    start.next = node;
  }

  private void removeNode(Node<K> node) {
    Node<K> prev = node.prev;
    Node<K> next = node.next;
    prev.next = next;
    next.prev = prev;
  }
}
