package com.sangam.trading.controller;

import com.sangam.trading.client.Trading212ApiException;
import com.sangam.trading.client.Trading212Client;
import com.sangam.trading.config.CredentialsProperties;
import com.sangam.trading.repository.AiDecisionRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final Trading212Client client;
    private final CredentialsProperties credentials;
    private final AiDecisionRepository aiDecisionRepository;

    public DashboardController(
            Trading212Client client,
            CredentialsProperties credentials,
            AiDecisionRepository aiDecisionRepository) {
        this.client = client;
        this.credentials = credentials;
        this.aiDecisionRepository = aiDecisionRepository;
    }

    @GetMapping
    public ResponseEntity<?> dashboard() {
        if (!credentials.isConfigured()) {
            return ResponseEntity.status(401).body(Map.of("error", "Credentials not configured"));
        }
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("summary", client.getAccountSummary());
            body.put("positions", client.getPositions());
            body.put("decisions", aiDecisionRepository.findTop5ByOrderByTimestampDesc());
            return ResponseEntity.ok(body);
        } catch (Trading212ApiException e) {
            String message = e.getStatus() == 429
                    ? "Trading 212 rate limit reached. Please wait a few seconds and refresh."
                    : e.getMessage();
            return ResponseEntity.status(e.getStatus()).body(Map.of("error", message));
        }
    }
}
