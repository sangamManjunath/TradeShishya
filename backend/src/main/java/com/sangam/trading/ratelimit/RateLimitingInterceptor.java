package com.sangam.trading.ratelimit;

import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RateLimitingInterceptor implements ClientHttpRequestInterceptor {

    private static final int MAX_429_RETRIES = 2;

    private final Map<String, RateLimiter> endpointLimiters = new ConcurrentHashMap<>();
    private final EndpointRateGate rateGate;

    public RateLimitingInterceptor(EndpointRateGate rateGate) {
        this.rateGate = rateGate;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        String path = normalizePath(request.getURI());
        String gateKey = EndpointRateGate.keyForPath(path);
        RateLimiter limiter = endpointLimiters.computeIfAbsent(gateKey,
                k -> new RateLimiter(getLimitForEndpoint(path), getWindowForEndpoint(path)));
        try {
            rateGate.await(gateKey, EndpointRateGate.minIntervalForPath(path));
            limiter.acquire();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Rate limit wait interrupted", e);
        }

        ClientHttpResponse response = null;
        for (int attempt = 0; attempt <= MAX_429_RETRIES; attempt++) {
            response = execution.execute(request, body);
            limiter.updateFromHeaders(response.getHeaders());
            if (response.getStatusCode().value() != 429 || attempt == MAX_429_RETRIES) {
                return response;
            }
            response.close();
            try {
                long waitMs = limiter.getWaitMsBeforeRetry();
                Thread.sleep(Math.max(waitMs, EndpointRateGate.minIntervalForPath(path)));
                rateGate.await(gateKey, EndpointRateGate.minIntervalForPath(path));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Rate limit retry interrupted", e);
            }
        }
        return response;
    }

    private String normalizePath(URI uri) {
        String path = uri.getPath();
        if (path == null) {
            return "/";
        }
        return path.replaceAll("/\\d+", "/{id}");
    }

    private int getLimitForEndpoint(String path) {
        if (path.contains("/orders") && path.contains("limit")) return 1;
        if (path.contains("/orders")) return 30;
        if (path.contains("/account/summary")) return 1;
        if (path.contains("/positions")) return 1;
        if (path.contains("/instruments")) return 1;
        return 10;
    }

    private long getWindowForEndpoint(String path) {
        if (path.contains("/account/summary")) return 5;
        if (path.contains("/metadata/instruments")) return 50;
        if (path.contains("/metadata/exchanges")) return 30;
        if (path.contains("/orders/limit") || path.contains("/orders/stop")) return 2;
        return 60;
    }
}
