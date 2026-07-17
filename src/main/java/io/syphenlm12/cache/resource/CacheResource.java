package io.syphenlm12.cache.resource;

import io.syphenlm12.cache.model.PutRequest;
import io.syphenlm12.cache.service.CacheService;
import org.jetbrains.annotations.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cache")
public class CacheResource {

  private final CacheService<String, String> cacheService;

  // Constructor injection replaces @Autowired field injection
  public CacheResource(CacheService<String, String> cacheService) {
    this.cacheService = cacheService;
  }

  /**
   * GET endpoint to retrieve a value from the cache by key
   *
   * @param key the cache key
   * @return ResponseEntity with the cached value or 404 if not found
   */
  @GetMapping
  public ResponseEntity<@NotNull String> get(@RequestParam String key) {
    String value = cacheService.get(key);
    if (value == null) {
      return ResponseEntity.notFound().build();
    }
    return ResponseEntity.ok(value);
  }

  /**
   * PUT endpoint to store a value in the cache
   *
   * @param putRequest the request containing key, value, and TTL
   * @return ResponseEntity with success message
   */
  @PutMapping
  public ResponseEntity<@NotNull String> put(@RequestBody PutRequest<String, String> putRequest) {
    cacheService.put(putRequest);
    return ResponseEntity.ok("Value cached successfully for key: " + putRequest.getKey());
  }
}