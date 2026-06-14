package com.sangam.trading.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.sangam.trading.client.Trading212Client;
import com.sangam.trading.config.CredentialsProperties;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/history")
public class HistoryController {

    private final Trading212Client client;
    private final CredentialsProperties credentials;

    public HistoryController(Trading212Client client, CredentialsProperties credentials) {
        this.client = client;
        this.credentials = credentials;
    }

    @GetMapping("/dividends")
    public ResponseEntity<?> dividends() {
        return proxy(() -> client.getDividends());
    }

    @GetMapping("/orders")
    public ResponseEntity<?> orders() {
        return proxy(() -> client.getHistoricalOrders());
    }

    @GetMapping("/transactions")
    public ResponseEntity<?> transactions() {
        return proxy(() -> client.getTransactions());
    }

    @GetMapping("/exports")
    public ResponseEntity<?> exports() {
        return proxy(() -> client.listExports());
    }

    @PostMapping("/exports")
    public ResponseEntity<?> requestExport(@RequestBody Map<String, Object> body) {
        return proxy(() -> client.requestExport(body));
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
