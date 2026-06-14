package com.sangam.trading.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.sangam.trading.auth.Trading212Auth;
import com.sangam.trading.config.CredentialsProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;

@Service
public class Trading212Client {

    private static final Logger log = LoggerFactory.getLogger(Trading212Client.class);

    private final RestClient restClient;
    private final CredentialsProperties credentials;
    private final Trading212ResponseCache responseCache;

    @Value("${trading212.live.url}")
    private String liveUrl;

    @Value("${trading212.demo.url}")
    private String demoUrl;

    public Trading212Client(
            RestClient.Builder restClientBuilder,
            CredentialsProperties credentials,
            Trading212ResponseCache responseCache) {
        this.restClient = restClientBuilder.build();
        this.credentials = credentials;
        this.responseCache = responseCache;
    }

    public String getBaseUrl() {
        return baseUrlForMode(credentials.getMode());
    }

    private String baseUrlForMode(String mode) {
        return "live".equalsIgnoreCase(mode) ? liveUrl : demoUrl;
    }

    public JsonNode get(String path) {
        return exchange("GET", path, null);
    }

    public JsonNode post(String path, Object body) {
        return exchange("POST", path, body);
    }

    public JsonNode delete(String path) {
        return exchange("DELETE", path, null);
    }

    private JsonNode exchange(String method, String path, Object body) {
        RestClient.RequestBodySpec spec = restClient.method(org.springframework.http.HttpMethod.valueOf(method))
                .uri(getBaseUrl() + path)
                .header("Authorization", credentials.getAuthHeader())
                .header("Content-Type", "application/json");
        try {
            RestClient.ResponseSpec responseSpec = body != null
                    ? spec.body(body).retrieve()
                    : spec.retrieve();
            return responseSpec.body(JsonNode.class);
        } catch (RestClientResponseException e) {
            throw new Trading212ApiException(e.getStatusCode().value(), e.getResponseBodyAsString(), path);
        }
    }

    private String unauthorizedHint() {
        String mode = credentials.getMode();
        return "401 Unauthorized: API keys do not match the selected environment ("
                + mode + "). "
                + "Keys created in the Live account only work with 'Live' mode; "
                + "Demo/Paper keys only work with 'Demo' mode. "
                + "Regenerate keys in Trading 212 → Settings → API for the environment you need.";
    }

    /**
     * Probes environments with spacing to avoid HTTP 429 (max 2 calls, 5.5s apart).
     */
    public Optional<String> detectWorkingEnvironment() {
        return detectWorkingEnvironment(credentials.getMode());
    }

    private Optional<String> detectWorkingEnvironment(String tryFirst) {
        if (pingAccountSummary(tryFirst)) {
            return Optional.of(tryFirst);
        }
        String other = "live".equalsIgnoreCase(tryFirst) ? "demo" : "live";
        sleepBetweenProbes();
        if (pingAccountSummary(other)) {
            return Optional.of(other);
        }
        return Optional.empty();
    }

    private void sleepBetweenProbes() {
        try {
            Thread.sleep(5500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public void ensureCorrectEnvironment() throws IOException {
        if (!credentials.isConfigured()) {
            return;
        }
        if (pingAccountSummary(credentials.getMode())) {
            return;
        }
        Optional<String> detected = detectWorkingEnvironment();
        if (detected.isPresent() && !detected.get().equalsIgnoreCase(credentials.getMode())) {
            log.info("Correcting Trading 212 mode from {} to {}", credentials.getMode(), detected.get());
            credentials.save(credentials.getApiKey(), credentials.getApiSecret(), detected.get(),
                    credentials.getLlmApiKey());
        }
    }

    private boolean pingAccountSummary(String mode) {
        try {
            fetchAccountSummary(mode);
            return true;
        } catch (Trading212ApiException e) {
            if (e.getStatus() == 429) {
                throw e;
            }
            return false;
        }
    }

    private JsonNode fetchAccountSummary(String mode) {
        return responseCache.getAccountSummary(mode).orElseGet(() -> {
            JsonNode data = fetchLive(mode, "/equity/account/summary");
            responseCache.putAccountSummary(mode, data);
            return data;
        });
    }

    private JsonNode fetchLive(String mode, String path) {
        String auth = Trading212Auth.getAuthHeader(credentials.getApiKey(), credentials.getApiSecret());
        try {
            return restClient.get()
                    .uri(baseUrlForMode(mode) + path)
                    .header("Authorization", auth)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientResponseException e) {
            throw new Trading212ApiException(e.getStatusCode().value(), e.getResponseBodyAsString(), path);
        }
    }

    public Map<String, Object> testConnection() {
        String selectedMode = credentials.getMode();
        try {
            if (pingAccountSummary(selectedMode)) {
                return Map.of(
                        "success", true,
                        "mode", selectedMode,
                        "message", "Connected successfully (" + selectedMode + " account)");
            }
            Optional<String> detected = detectWorkingEnvironment();
            if (detected.isPresent()) {
                String correct = detected.get();
                credentials.save(credentials.getApiKey(), credentials.getApiSecret(), correct,
                        credentials.getLlmApiKey());
                return Map.of(
                        "success", true,
                        "mode", correct,
                        "message", "Connected using " + correct + " mode. Your API keys belong to the "
                                + correct + " account — mode was corrected automatically (was: " + selectedMode + ").");
            }
            return Map.of(
                    "success", false,
                    "status", 401,
                    "message", unauthorizedHint());
        } catch (Trading212ApiException e) {
            String message = e.getStatus() == 429
                    ? "Rate limit reached. Wait 10 seconds before testing again."
                    : e.getMessage();
            return Map.of("success", false, "status", e.getStatus(), "message", message);
        } catch (IOException e) {
            return Map.of("success", false, "message", "Failed to save corrected mode: " + e.getMessage());
        } catch (Exception e) {
            return Map.of(
                    "success", false,
                    "message", e.getMessage() != null ? e.getMessage() : "Connection failed");
        }
    }

    // --- Account ---
    public JsonNode getAccountSummary() {
        String mode = credentials.getMode();
        return responseCache.getAccountSummary(mode).orElseGet(() -> {
            JsonNode data = get("/equity/account/summary");
            responseCache.putAccountSummary(mode, data);
            return data;
        });
    }

    // --- Instruments ---
    public JsonNode getExchanges() {
        return get("/equity/metadata/exchanges");
    }

    public JsonNode getInstruments() {
        return get("/equity/metadata/instruments");
    }

    // --- Orders ---
    public JsonNode getPendingOrders() {
        return get("/equity/orders");
    }

    public JsonNode getOrderById(long id) {
        return get("/equity/orders/" + id);
    }

    public JsonNode placeLimitOrder(Map<String, Object> order) {
        return post("/equity/orders/limit", order);
    }

    public JsonNode placeMarketOrder(Map<String, Object> order) {
        return post("/equity/orders/market", order);
    }

    public JsonNode placeStopOrder(Map<String, Object> order) {
        return post("/equity/orders/stop", order);
    }

    public JsonNode placeStopLimitOrder(Map<String, Object> order) {
        return post("/equity/orders/stop_limit", order);
    }

    public JsonNode cancelOrder(long id) {
        return delete("/equity/orders/" + id);
    }

    // --- Positions ---
    public JsonNode getPositions() {
        String mode = credentials.getMode();
        return responseCache.getPositions(mode).orElseGet(() -> {
            JsonNode data = get("/equity/positions");
            responseCache.putPositions(mode, data);
            return data;
        });
    }

    // --- History ---
    public JsonNode getDividends() {
        return get("/equity/history/dividends");
    }

    public JsonNode getHistoricalOrders() {
        return get("/equity/history/orders");
    }

    public JsonNode getTransactions() {
        return get("/equity/history/transactions");
    }

    public JsonNode listExports() {
        return get("/equity/history/exports");
    }

    public JsonNode requestExport(Map<String, Object> request) {
        return post("/equity/history/exports", request);
    }
}
