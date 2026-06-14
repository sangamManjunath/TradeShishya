package com.sangam.trading.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import com.sangam.trading.config.CredentialsProperties;

import java.util.Map;

@Service
public class OllamaService {

    private final RestClient restClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${llm.provider:nim}")
    private String provider;

    @Value("${llm.nim.url:https://integrate.api.nvidia.com/v1/chat/completions}")
    private String nvidiaUrl;

    @Value("${llm.nim.model:nvidia/nemotron-3-ultra-550b-a55b}")
    private String nvidiaModel;

    private final CredentialsProperties credentials;

    @Value("${llm.ollama.url:http://localhost:11434/api/generate}")
    private String ollamaUrl;

    @Value("${llm.ollama.model:llama3}")
    private String ollamaModel;

    public OllamaService(CredentialsProperties credentials) {
        this.restClient = RestClient.create();
        this.credentials = credentials;
    }

    public String analyze(String prompt) {
        try {
            if ("nim".equalsIgnoreCase(provider)) {
                String nvidiaApiKey = credentials.getLlmApiKey();
                if (nvidiaApiKey == null || nvidiaApiKey.isBlank()) {
                    return "";
                }

                ObjectNode body = objectMapper.createObjectNode();
                body.put("model", nvidiaModel);

                ArrayNode messages = objectMapper.createArrayNode();
                ObjectNode message = objectMapper.createObjectNode();
                message.put("role", "user");
                message.put("content", prompt);
                messages.add(message);
                body.set("messages", messages);

                body.put("temperature", 1);
                body.put("top_p", 0.95);
                body.put("max_tokens", 16384);
                body.put("stream", false);

                ObjectNode extraBody = objectMapper.createObjectNode();
                ObjectNode chatTemplateKwargs = objectMapper.createObjectNode();
                chatTemplateKwargs.put("enable_thinking", true);
                extraBody.set("chat_template_kwargs", chatTemplateKwargs);
                extraBody.put("reasoning_budget", 16384);
                body.set("extra_body", extraBody);

                JsonNode response = restClient.post()
                        .uri(nvidiaUrl)
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + nvidiaApiKey)
                        .body(body)
                        .retrieve()
                        .body(JsonNode.class);

                if (response != null && response.has("choices") && response.get("choices").isArray()
                        && response.get("choices").size() > 0) {
                    JsonNode choice = response.get("choices").get(0);
                    if (choice.has("message") && choice.get("message").has("content")) {
                        return choice.get("message").get("content").asText();
                    }
                    if (choice.has("delta") && choice.get("delta").has("content")) {
                        return choice.get("delta").get("content").asText();
                    }
                }
                return response != null ? response.toString() : "";
            }

            ObjectNode body = objectMapper.createObjectNode();
            body.put("model", ollamaModel);
            body.put("prompt", prompt);
            body.put("stream", false);
            JsonNode response = restClient.post()
                    .uri(ollamaUrl)
                    .header("Content-Type", "application/json")
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            if (response != null && response.has("response")) {
                return response.get("response").asText();
            }
            return response != null ? response.toString() : "";
        } catch (Exception e) {
            return "";
        }
    }

    public String buildTradingPrompt(Map<String, Object> context) {
        return """
                You are an expert trading assistant. Analyze the following data and return ONLY a JSON object.

                PORTFOLIO: %s
                POSITIONS: %s
                MARKET: %s

                Return JSON with: action (BUY|SELL|HOLD), symbol, quantity, limitPrice, stopLoss, takeProfit, confidence (0-100), reasoning
                """
                .formatted(
                        context.getOrDefault("portfolio", "{}"),
                        context.getOrDefault("positions", "[]"),
                        context.getOrDefault("market", "{}"));
    }
}
