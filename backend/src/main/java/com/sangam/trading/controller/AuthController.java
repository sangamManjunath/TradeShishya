package com.sangam.trading.controller;

import com.sangam.trading.client.Trading212Client;
import com.sangam.trading.client.Trading212ResponseCache;
import com.sangam.trading.config.CredentialsProperties;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final CredentialsProperties credentials;
    private final Trading212Client trading212Client;
    private final Trading212ResponseCache responseCache;

    public AuthController(
            CredentialsProperties credentials,
            Trading212Client trading212Client,
            Trading212ResponseCache responseCache) {
        this.credentials = credentials;
        this.trading212Client = trading212Client;
        this.responseCache = responseCache;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of(
                "configured", credentials.isConfigured(),
                "mode", credentials.getMode(),
                "credentialsPath", credentials.getCredentialsPath().toString(),
                "llmConfigured", credentials.isLlmConfigured());
    }

    @PostMapping("/test")
    public Map<String, Object> testConnection(@RequestBody(required = false) Map<String, String> body) {
        if (body != null && body.containsKey("apiKey") && body.containsKey("apiSecret")) {
            String llmKey = body.getOrDefault("llmApiKey", "").trim();
            if (llmKey.isBlank()) {
                return Map.of("success", false, "message", "LLM API key is required");
            }
            try {
                credentials.save(
                        body.get("apiKey").trim(),
                        body.get("apiSecret").trim(),
                        body.getOrDefault("mode", "demo"),
                        llmKey);
                responseCache.invalidateAll();
            } catch (Exception e) {
                return Map.of("success", false, "message", "Failed to save: " + e.getMessage());
            }
        }
        if (!credentials.isConfigured()) {
            return Map.of(
                    "success", false,
                    "message",
                    "Edit config/credentials.properties with your API_KEY and API_SECRET, or submit them here.");
        }
        credentials.reload();
        return trading212Client.testConnection();
    }

    @PostMapping("/setup")
    public ResponseEntity<Map<String, Object>> setup(@RequestBody Map<String, String> body) {
        String key = body.get("apiKey");
        String secret = body.get("apiSecret");
        String mode = body.getOrDefault("mode", "demo");
        String llmKey = body.getOrDefault("llmApiKey", "");
        if (key == null || secret == null || key.isBlank() || secret.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "message", "API key and secret are required"));
        }
        if (llmKey == null || llmKey.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "message", "LLM API key is required"));
        }
        try {
            credentials.save(key.trim(), secret.trim(), mode, llmKey.trim());
            responseCache.invalidateAll();
            Map<String, Object> test = trading212Client.testConnection();
            return ResponseEntity.ok(test);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/llm/clear")
    public Map<String, Object> clearLlmKey() {
        try {
            credentials.save(credentials.getApiKey(), credentials.getApiSecret(), credentials.getMode(), "");
            responseCache.invalidateAll();
            return Map.of("success", true, "message", "LLM key cleared");
        } catch (Exception e) {
            return Map.of("success", false, "message", e.getMessage());
        }
    }
}
