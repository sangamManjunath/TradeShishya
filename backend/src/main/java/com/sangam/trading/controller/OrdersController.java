package com.sangam.trading.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.sangam.trading.client.Trading212Client;
import com.sangam.trading.config.CredentialsProperties;
import com.sangam.trading.model.OrderRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/orders")
public class OrdersController {

    private final Trading212Client client;
    private final CredentialsProperties credentials;

    public OrdersController(Trading212Client client, CredentialsProperties credentials) {
        this.client = client;
        this.credentials = credentials;
    }

    @GetMapping
    public ResponseEntity<?> pending() {
        return requireAuth(() -> client.getPendingOrders());
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> byId(@PathVariable long id) {
        return requireAuth(() -> client.getOrderById(id));
    }

    @PostMapping("/limit")
    public ResponseEntity<?> limit(@RequestBody Map<String, Object> body) {
        return requireAuth(() -> client.placeLimitOrder(body));
    }

    @PostMapping("/market")
    public ResponseEntity<?> market(@RequestBody Map<String, Object> body) {
        return requireAuth(() -> client.placeMarketOrder(body));
    }

    @PostMapping("/stop")
    public ResponseEntity<?> stop(@RequestBody Map<String, Object> body) {
        return requireAuth(() -> client.placeStopOrder(body));
    }

    @PostMapping("/stop-limit")
    public ResponseEntity<?> stopLimit(@RequestBody Map<String, Object> body) {
        return requireAuth(() -> client.placeStopLimitOrder(body));
    }

    @PostMapping("/execute")
    public ResponseEntity<?> execute(@RequestBody OrderRequest order) {
        return requireAuth(() -> {
            BigDecimal quantity = order.getQuantity() != null ? order.getQuantity() : BigDecimal.ZERO;
            if (order.getAction() != null && order.getAction().equalsIgnoreCase("SELL")) {
                quantity = quantity.negate();
            }

            Map<String, Object> payload = new HashMap<>();
            payload.put("symbol", order.getSymbol());
            payload.put("quantity", quantity);

            boolean hasLimit = order.getLimitPrice() != null;
            boolean hasStop = order.getStopLoss() != null;

            if (hasLimit && hasStop) {
                payload.put("limitPrice", order.getLimitPrice());
                payload.put("stopPrice", order.getStopLoss());
                return client.placeStopLimitOrder(payload);
            }
            if (hasLimit) {
                payload.put("limitPrice", order.getLimitPrice());
                return client.placeLimitOrder(payload);
            }
            if (hasStop) {
                payload.put("stopPrice", order.getStopLoss());
                return client.placeStopOrder(payload);
            }
            return client.placeMarketOrder(payload);
        });
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> cancel(@PathVariable long id) {
        return requireAuth(() -> client.cancelOrder(id));
    }

    private ResponseEntity<?> requireAuth(ApiCall call) {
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
