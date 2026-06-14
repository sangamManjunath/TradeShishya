package com.sangam.trading.client;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class Trading212ResponseCache {

    private static final long SUMMARY_TTL_MS = 6000;
    private static final long POSITIONS_TTL_MS = 2000;

    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public Optional<JsonNode> getAccountSummary(String mode) {
        return get(cacheKey("summary", mode), SUMMARY_TTL_MS);
    }

    public void putAccountSummary(String mode, JsonNode data) {
        put(cacheKey("summary", mode), data);
    }

    public Optional<JsonNode> getPositions(String mode) {
        return get(cacheKey("positions", mode), POSITIONS_TTL_MS);
    }

    public void putPositions(String mode, JsonNode data) {
        put(cacheKey("positions", mode), data);
    }

    public void invalidateAll() {
        cache.clear();
    }

    private String cacheKey(String type, String mode) {
        return type + ":" + mode;
    }

    private Optional<JsonNode> get(String key, long ttlMs) {
        CacheEntry entry = cache.get(key);
        if (entry == null || entry.isExpired(ttlMs)) {
            return Optional.empty();
        }
        return Optional.of(entry.data);
    }

    private void put(String key, JsonNode data) {
        cache.put(key, new CacheEntry(data, Instant.now()));
    }

    private record CacheEntry(JsonNode data, Instant storedAt) {
        boolean isExpired(long ttlMs) {
            return Instant.now().toEpochMilli() - storedAt.toEpochMilli() > ttlMs;
        }
    }
}
