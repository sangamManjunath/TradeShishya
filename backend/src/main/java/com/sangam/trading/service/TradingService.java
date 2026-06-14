package com.sangam.trading.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.sangam.trading.client.Trading212Client;
import com.sangam.trading.config.CredentialsProperties;
import com.sangam.trading.entity.AiDecisionEntity;
import com.sangam.trading.entity.TradeEntity;
import com.sangam.trading.llm.LLMResponseParser;
import com.sangam.trading.llm.OllamaService;
import com.sangam.trading.model.OrderRequest;
import com.sangam.trading.repository.AiDecisionRepository;
import com.sangam.trading.repository.TradeRepository;
import com.sangam.trading.risk.RiskManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service
public class TradingService {

    private final Trading212Client client;
    private final CredentialsProperties credentials;
    private final RiskManager riskManager;
    private final OllamaService ollamaService;
    private final LLMResponseParser llmParser;
    private final TradeRepository tradeRepository;
    private final AiDecisionRepository aiDecisionRepository;
    private final WebSocketNotifier notifier;

    @Value("${trading.auto-enabled:false}")
    private volatile boolean autoTradingEnabled;

    @Value("${trading.auto-symbol:AAPL_US_EQ}")
    private String autoSymbol;

    public TradingService(
            Trading212Client client,
            CredentialsProperties credentials,
            RiskManager riskManager,
            OllamaService ollamaService,
            LLMResponseParser llmParser,
            TradeRepository tradeRepository,
            AiDecisionRepository aiDecisionRepository,
            WebSocketNotifier notifier) {
        this.client = client;
        this.credentials = credentials;
        this.riskManager = riskManager;
        this.ollamaService = ollamaService;
        this.llmParser = llmParser;
        this.tradeRepository = tradeRepository;
        this.aiDecisionRepository = aiDecisionRepository;
        this.notifier = notifier;
    }

    public boolean isAutoTradingEnabled() {
        return autoTradingEnabled && !riskManager.isTradingPaused();
    }

    public void setAutoTradingEnabled(boolean enabled) {
        this.autoTradingEnabled = enabled;
    }

    public void killSwitch() {
        riskManager.pauseTrading("Kill switch activated");
        try {
            JsonNode orders = client.getPendingOrders();
            if (orders != null && orders.isArray()) {
                for (JsonNode order : orders) {
                    if (order.has("id")) {
                        client.cancelOrder(order.get("id").asLong());
                    }
                }
            }
        } catch (Exception ignored) {
            // Best effort cancel
        }
        notifier.sendRiskAlert("CRITICAL", "Kill Switch", "All trading paused; cancel orders attempted");
    }

    public Map<String, Object> executeOrder(OrderRequest req, AiDecisionEntity decision) {
        if (!credentials.isConfigured()) {
            return Map.of("error", "Configure API credentials first");
        }
        if (riskManager.isTradingPaused()) {
            return Map.of("error", "Trading is paused by risk control");
        }

        BigDecimal quantity = req.getQuantity() != null ? req.getQuantity() : BigDecimal.ZERO;
        if (req.getAction() != null && req.getAction().equalsIgnoreCase("SELL")) {
            quantity = quantity.negate();
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("symbol", req.getSymbol());
        payload.put("quantity", quantity);

        JsonNode response;
        boolean hasLimit = req.getLimitPrice() != null;
        boolean hasStop = req.getStopLoss() != null;
        if (hasLimit && hasStop) {
            payload.put("limitPrice", req.getLimitPrice());
            payload.put("stopPrice", req.getStopLoss());
            response = client.placeStopLimitOrder(payload);
        } else if (hasLimit) {
            payload.put("limitPrice", req.getLimitPrice());
            response = client.placeLimitOrder(payload);
        } else if (hasStop) {
            payload.put("stopPrice", req.getStopLoss());
            response = client.placeStopOrder(payload);
        } else {
            response = client.placeMarketOrder(payload);
        }

        TradeEntity trade = new TradeEntity();
        trade.setId(UUID.randomUUID().toString());
        trade.setTimestamp(Instant.now());
        trade.setSymbol(req.getSymbol());
        trade.setAction(req.getAction());
        trade.setQuantity(req.getQuantity());
        trade.setLimitPrice(req.getLimitPrice());
        trade.setStopLoss(req.getStopLoss());
        trade.setTakeProfit(req.getTakeProfit());
        trade.setStatus(response.has("status") ? response.get("status").asText() : "executed");
        if (response.has("price")) {
            trade.setPrice(new BigDecimal(response.get("price").asText()));
        } else if (response.has("executionPrice")) {
            trade.setPrice(new BigDecimal(response.get("executionPrice").asText()));
        }
        tradeRepository.save(trade);

        if (decision != null) {
            decision.setExecuted(true);
            decision.setExecutionTradeId(trade.getId());
            aiDecisionRepository.save(decision);
        }

        return Map.of("success", true, "tradeId", trade.getId(), "response", response);
    }

    public void triggerAutoTradeIfReady() {
        if (isAutoTradingEnabled()) {
            processAutoTrade();
        }
    }

    @Scheduled(fixedDelayString = "${trading.auto-interval-ms:30000}")
    public void processAutoTrade() {
        if (!isAutoTradingEnabled() || !credentials.isConfigured()) {
            return;
        }

        try {
            Optional<AiDecisionEntity> maybeDecision = aiDecisionRepository
                    .findFirstByExecutedFalseOrderByTimestampDesc();
            if (maybeDecision.isPresent()) {
                AiDecisionEntity decision = maybeDecision.get();
                if (decision.getParsedAction() != null && decision.getParsedQuantity() != null
                        && decision.getParsedQuantity().compareTo(BigDecimal.ZERO) != 0) {
                    OrderRequest req = new OrderRequest();
                    req.setAction(decision.getParsedAction());
                    req.setSymbol(decision.getSymbol());
                    req.setQuantity(decision.getParsedQuantity());
                    req.setLimitPrice(decision.getParsedLimitPrice());
                    req.setStopLoss(decision.getParsedStopLoss());
                    req.setTakeProfit(decision.getParsedTakeProfit());
                    executeOrder(req, decision);
                    return;
                }
            }

            Map<String, Object> result = runAiAnalysis(autoSymbol);
            if (result.containsKey("order") && result.get("order") instanceof OrderRequest) {
                OrderRequest req = (OrderRequest) result.get("order");
                Optional<AiDecisionEntity> lastDecision = aiDecisionRepository
                        .findFirstByExecutedFalseOrderByTimestampDesc();
                lastDecision.ifPresent(decision -> executeOrder(req, decision));
            }
        } catch (Exception ignored) {
            // ignore auto-trade failures to avoid scheduler stopping
        }
    }

    public Map<String, Object> runAiAnalysis(String symbol) {
        if (!credentials.isConfigured()) {
            return Map.of("error", "Configure API credentials first");
        }
        JsonNode summary = client.getAccountSummary();
        JsonNode positions = client.getPositions();
        Map<String, Object> context = Map.of(
                "portfolio", summary != null ? summary.toString() : "{}",
                "positions", positions != null ? positions.toString() : "[]",
                "market", Map.of("symbol", symbol));
        String prompt = ollamaService.buildTradingPrompt(context);
        String llmResponse = ollamaService.analyze(prompt);

        AiDecisionEntity decision = new AiDecisionEntity();
        decision.setSymbol(symbol);
        decision.setPromptUsed(prompt);
        decision.setLlmResponse(llmResponse);
        decision.setExecuted(false);

        Optional<OrderRequest> parsed = llmParser.parse(llmResponse);
        parsed.ifPresent(req -> {
            decision.setParsedAction(req.getAction());
            decision.setParsedQuantity(req.getQuantity());
            decision.setParsedLimitPrice(req.getLimitPrice());
            decision.setParsedStopLoss(req.getStopLoss());
            decision.setParsedTakeProfit(req.getTakeProfit());
            decision.setConfidence(req.getConfidence());
            notifier.sendAiDecision(Map.of(
                    "timestamp", decision.getTimestamp(),
                    "symbol", req.getSymbol(),
                    "action", req.getAction(),
                    "confidence", req.getConfidence() != null ? req.getConfidence() : 0,
                    "reasoning", req.getReasoning() != null ? req.getReasoning() : ""));
        });
        aiDecisionRepository.save(decision);

        Map<String, Object> result = new HashMap<>();
        result.put("llmResponse", llmResponse);
        result.put("decisionId", decision.getId());
        parsed.ifPresent(req -> result.put("order", req));
        return result;
    }

    public List<TradeEntity> getTradeHistory() {
        return tradeRepository.findAll();
    }

    public List<AiDecisionEntity> getRecentDecisions() {
        return aiDecisionRepository.findTop5ByOrderByTimestampDesc();
    }
}
