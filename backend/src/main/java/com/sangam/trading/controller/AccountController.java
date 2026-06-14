package com.sangam.trading.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.sangam.trading.client.Trading212ApiException;
import com.sangam.trading.client.Trading212Client;
import com.sangam.trading.config.CredentialsProperties;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/account")
public class AccountController {

    private final Trading212Client client;
    private final CredentialsProperties credentials;

    public AccountController(Trading212Client client, CredentialsProperties credentials) {
        this.client = client;
        this.credentials = credentials;
    }

    @GetMapping("/summary")
    public ResponseEntity<?> summary() {
        if (!credentials.isConfigured()) {
            return ResponseEntity.status(401).body(Map.of("error", "Credentials not configured"));
        }
        try {
            JsonNode data = client.getAccountSummary();
            return ResponseEntity.ok(data);
        } catch (Trading212ApiException e) {
            String message = e.getStatus() == 429
                    ? "Rate limit reached for account summary (max 1 request per 5 seconds). Wait a few seconds and try again."
                    : e.getMessage();
            return ResponseEntity.status(e.getStatus()).body(Map.of("error", message));
        }
    }
}
