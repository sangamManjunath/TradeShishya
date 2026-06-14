package com.sangam.trading.risk;

import com.sangam.trading.model.OrderRequest;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RiskManager {

    private static final double MAX_POSITION_PCT = 0.20;
    private static final double MAX_DAILY_LOSS_PCT = 0.05;
    private static final int MAX_ORDERS_PER_DAY = 50;
    private static final long COOLDOWN_MS = 5 * 60 * 1000;
    private static final int CONSECUTIVE_LOSS_LIMIT = 3;

    private final Map<String, Long> symbolCooldown = new ConcurrentHashMap<>();
    private volatile boolean tradingPaused;
    private String lastRejectReason = "";

    public boolean canExecuteTrade(OrderRequest order, Map<String, Object> accountSummary, List<?> todayTrades) {
        lastRejectReason = "";
        if (tradingPaused) {
            lastRejectReason = "Trading is paused (kill switch or daily loss limit)";
            return false;
        }
        if (todayTrades != null && todayTrades.size() >= MAX_ORDERS_PER_DAY) {
            lastRejectReason = "Max orders per day (" + MAX_ORDERS_PER_DAY + ") reached";
            return false;
        }
        if (isInCooldown(order.getSymbol())) {
            lastRejectReason = "Symbol cooldown active (5 min between trades)";
            return false;
        }
        if (order.getStopLoss() == null && ("BUY".equals(order.getAction()) || "SELL".equals(order.getAction()))) {
            lastRejectReason = "Stop loss is mandatory for new trades";
            return false;
        }
        if (wouldExceedMaxPositionSize(order, accountSummary)) {
            lastRejectReason = "Would exceed max position size (20% of portfolio)";
            return false;
        }
        return true;
    }

    private boolean wouldExceedMaxPositionSize(OrderRequest order, Map<String, Object> account) {
        if (account == null || order.getQuantity() == null) {
            return false;
        }
        Object equity = account.get("total");
        if (equity == null) {
            equity = account.get("equity");
        }
        if (equity == null) {
            return false;
        }
        BigDecimal total = new BigDecimal(equity.toString());
        BigDecimal orderValue = order.getLimitPrice() != null
                ? order.getLimitPrice().multiply(order.getQuantity().abs())
                : order.getQuantity().abs().multiply(BigDecimal.valueOf(100));
        return orderValue.compareTo(total.multiply(BigDecimal.valueOf(MAX_POSITION_PCT))) > 0;
    }

    public boolean isInCooldown(String symbol) {
        Long until = symbolCooldown.get(symbol);
        return until != null && System.currentTimeMillis() < until;
    }

    public void recordTrade(String symbol) {
        symbolCooldown.put(symbol, System.currentTimeMillis() + COOLDOWN_MS);
    }

    public void pauseTrading(String reason) {
        tradingPaused = true;
        lastRejectReason = reason;
    }

    public void resumeTrading() {
        tradingPaused = false;
    }

    public boolean isTradingPaused() {
        return tradingPaused;
    }

    public String getLastRejectReason() {
        return lastRejectReason;
    }
}
