package com.sangam.trading.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.sangam.trading.client.Trading212Client;
import com.sangam.trading.config.CredentialsProperties;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/portfolio")
public class PortfolioController {

    private final Trading212Client client;
    private final CredentialsProperties credentials;

    public PortfolioController(Trading212Client client, CredentialsProperties credentials) {
        this.client = client;
        this.credentials = credentials;
    }

    @GetMapping("/positions")
    public ResponseEntity<?> positions() {
        return proxy(() -> client.getPositions());
    }

    @GetMapping("/instruments")
    public ResponseEntity<?> instruments() {
        return proxy(() -> client.getInstruments());
    }

    @GetMapping("/exchanges")
    public ResponseEntity<?> exchanges() {
        return proxy(() -> client.getExchanges());
    }

    private ResponseEntity<?> proxy(ApiCall call) {
        if (!credentials.isConfigured()) {
            return ResponseEntity.status(401).body(Map.of("error", "Credentials not configured"));
        }
        try {
            return ResponseEntity.ok(call.run());
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
    }

    @FunctionalInterface
    private interface ApiCall {
        JsonNode run();
    }
}
