package com.sangam.trading.ratelimit;

import org.springframework.http.HttpHeaders;

import java.util.List;
import java.util.Map;

public class RateLimiter {

    private final int maxRequests;
    private final long windowSeconds;
    private int remaining;
    private long resetTimestamp;

    public RateLimiter(int maxRequests, long windowSeconds) {
        this.maxRequests = maxRequests;
        this.windowSeconds = windowSeconds;
        this.remaining = maxRequests;
        this.resetTimestamp = System.currentTimeMillis() / 1000 + windowSeconds;
    }

    public synchronized void acquire() throws InterruptedException {
        long now = System.currentTimeMillis() / 1000;
        if (now >= resetTimestamp) {
            remaining = maxRequests;
            resetTimestamp = now + windowSeconds;
        }
        if (remaining <= 0) {
            long waitTime = (resetTimestamp - now) * 1000;
            if (waitTime > 0) {
                Thread.sleep(waitTime);
            }
            remaining = maxRequests;
            resetTimestamp = System.currentTimeMillis() / 1000 + windowSeconds;
        }
        remaining--;
    }

    public void updateFromHeaders(HttpHeaders headers) {
        updateFromHeaders(headers.toSingleValueMap());
    }

    public void updateFromHeaders(Map<String, String> headers) {
        if (headers.containsKey("x-ratelimit-remaining")) {
            this.remaining = Integer.parseInt(headers.get("x-ratelimit-remaining"));
        }
        if (headers.containsKey("x-ratelimit-reset")) {
            this.resetTimestamp = Long.parseLong(headers.get("x-ratelimit-reset"));
        }
        if (headers.containsKey("X-RateLimit-Remaining")) {
            this.remaining = Integer.parseInt(headers.get("X-RateLimit-Remaining"));
        }
        if (headers.containsKey("X-RateLimit-Reset")) {
            this.resetTimestamp = Long.parseLong(headers.get("X-RateLimit-Reset"));
        }
    }

    public int getRemaining() {
        return remaining;
    }

    public long getResetTimestamp() {
        return resetTimestamp;
    }

    public int getMaxRequests() {
        return maxRequests;
    }

    /** Milliseconds to wait before retrying after HTTP 429. */
    public long getWaitMsBeforeRetry() {
        long now = System.currentTimeMillis() / 1000;
        long waitSec = Math.max(1, resetTimestamp - now);
        return waitSec * 1000 + 500;
    }
}
