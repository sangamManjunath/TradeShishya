package com.sangam.trading.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sangam.trading.model.OrderRequest;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class LLMResponseParser {

    private static final Pattern JSON_BLOCK = Pattern.compile("```(?:json)?\\s*([\\s\\S]*?)```", Pattern.CASE_INSENSITIVE);
    private final ObjectMapper objectMapper = new ObjectMapper();

    public Optional<OrderRequest> parse(String llmResponse) {
        if (llmResponse == null || llmResponse.isBlank()) {
            return Optional.empty();
        }
        String json = extractJson(llmResponse);
        try {
            JsonNode node = objectMapper.readTree(json);
            String action = textOrNull(node, "action");
            if (action == null || "HOLD".equalsIgnoreCase(action)) {
                return Optional.empty();
            }
            OrderRequest req = new OrderRequest();
            req.setAction(action.toUpperCase());
            req.setSymbol(textOrNull(node, "symbol"));
            if (node.has("quantity") && !node.get("quantity").isNull()) {
                req.setQuantity(node.get("quantity").decimalValue());
            }
            if (node.has("limitPrice") && !node.get("limitPrice").isNull()) {
                req.setLimitPrice(new BigDecimal(node.get("limitPrice").asText()));
            }
            if (node.has("stopLoss") && !node.get("stopLoss").isNull()) {
                req.setStopLoss(new BigDecimal(node.get("stopLoss").asText()));
            }
            if (node.has("takeProfit") && !node.get("takeProfit").isNull()) {
                req.setTakeProfit(new BigDecimal(node.get("takeProfit").asText()));
            }
            if (node.has("confidence")) {
                req.setConfidence(node.get("confidence").asInt());
            }
            req.setReasoning(textOrNull(node, "reasoning"));
            if (req.getSymbol() == null || req.getQuantity() == null) {
                return Optional.empty();
            }
            return Optional.of(req);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private String extractJson(String raw) {
        Matcher m = JSON_BLOCK.matcher(raw);
        if (m.find()) {
            return m.group(1).trim();
        }
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return raw.substring(start, end + 1);
        }
        return raw.trim();
    }

    private String textOrNull(JsonNode node, String field) {
        return node.has(field) && !node.get(field).isNull() ? node.get(field).asText() : null;
    }
}
