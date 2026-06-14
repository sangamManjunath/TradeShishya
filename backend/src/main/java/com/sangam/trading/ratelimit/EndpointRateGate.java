package com.sangam.trading.ratelimit;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Enforces minimum spacing between calls to the same Trading 212 endpoint.
 * API docs: account summary = 1 request per 5 seconds.
 */
@Component
public class EndpointRateGate {

    private final Map<String, Long> lastRequestMs = new ConcurrentHashMap<>();
    private final Map<String, Object> locks = new ConcurrentHashMap<>();

    public void await(String endpointKey, long minIntervalMs) throws InterruptedException {
        Object lock = locks.computeIfAbsent(endpointKey, k -> new Object());
        synchronized (lock) {
            long now = System.currentTimeMillis();
            long last = lastRequestMs.getOrDefault(endpointKey, 0L);
            long wait = minIntervalMs - (now - last);
            if (wait > 0) {
                Thread.sleep(wait);
            }
            lastRequestMs.put(endpointKey, System.currentTimeMillis());
        }
    }

    public static long minIntervalForPath(String path) {
        if (path == null) {
            return 1000;
        }
        if (path.contains("/account/summary")) {
            return 5500;
        }
        if (path.contains("/metadata/instruments")) {
            return 51000;
        }
        if (path.contains("/metadata/exchanges")) {
            return 31000;
        }
        if (path.contains("/positions")) {
            return 1100;
        }
        if (path.contains("/orders") && !path.contains("/history")) {
            return path.contains("/limit") || path.contains("/stop") ? 2100 : 5100;
        }
        return 1000;
    }

    public static String keyForPath(String path) {
        if (path == null) {
            return "default";
        }
        if (path.contains("/account/summary")) {
            return "account-summary";
        }
        if (path.contains("/positions")) {
            return "positions";
        }
        if (path.contains("/metadata/instruments")) {
            return "instruments";
        }
        if (path.contains("/metadata/exchanges")) {
            return "exchanges";
        }
        if (path.contains("/orders")) {
            return "orders";
        }
        return path;
    }
}
