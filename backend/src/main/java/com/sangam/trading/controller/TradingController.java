package com.sangam.trading.controller;

import com.sangam.trading.entity.AiDecisionEntity;
import com.sangam.trading.entity.TradeEntity;
import com.sangam.trading.risk.RiskManager;
import com.sangam.trading.service.TradingService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/trading")
public class TradingController {

    private final TradingService tradingService;
    private final RiskManager riskManager;

    public TradingController(TradingService tradingService, RiskManager riskManager) {
        this.tradingService = tradingService;
        this.riskManager = riskManager;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of(
                "autoTrading", tradingService.isAutoTradingEnabled(),
                "paused", riskManager.isTradingPaused());
    }

    @PostMapping("/auto/start")
    public Map<String, Object> startAuto() {
        tradingService.setAutoTradingEnabled(true);
        riskManager.resumeTrading();
        tradingService.triggerAutoTradeIfReady();
        return Map.of("autoTrading", true);
    }

    @PostMapping("/auto/stop")
    public Map<String, Object> stopAuto() {
        tradingService.setAutoTradingEnabled(false);
        return Map.of("autoTrading", false);
    }

    @PostMapping("/kill-switch")
    public Map<String, Object> killSwitch() {
        tradingService.killSwitch();
        tradingService.setAutoTradingEnabled(false);
        return Map.of("paused", true, "message", "Kill switch activated");
    }

    @PostMapping("/analyze")
    public Map<String, Object> analyze(@RequestParam(defaultValue = "AAPL_US_EQ") String symbol) {
        return tradingService.runAiAnalysis(symbol);
    }

    @GetMapping("/history")
    public List<TradeEntity> history() {
        return tradingService.getTradeHistory();
    }

    @GetMapping("/decisions")
    public List<AiDecisionEntity> decisions() {
        return tradingService.getRecentDecisions();
    }
}
