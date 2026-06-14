package com.sangam.trading.service;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;

@Service
public class WebSocketNotifier {

    private final SimpMessagingTemplate messagingTemplate;

    public WebSocketNotifier(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void sendAiDecision(Map<String, Object> decision) {
        messagingTemplate.convertAndSend("/topic/ai-decision", decision);
    }

    public void sendTradeExecuted(Map<String, Object> trade) {
        messagingTemplate.convertAndSend("/topic/trade-executed", trade);
    }

    public void sendRiskAlert(String severity, String rule, String message) {
        messagingTemplate.convertAndSend("/topic/risk-alert", Map.of(
                "severity", severity,
                "rule", rule,
                "message", message,
                "timestamp", Instant.now().toString()
        ));
    }

    public void sendRateLimitWarning(String endpoint, int remaining, long resetInSeconds) {
        messagingTemplate.convertAndSend("/topic/rate-limit-warning", Map.of(
                "endpoint", endpoint,
                "remaining", remaining,
                "resetInSeconds", resetInSeconds
        ));
    }
}
