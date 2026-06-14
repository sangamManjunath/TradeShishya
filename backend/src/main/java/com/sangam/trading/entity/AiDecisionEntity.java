package com.sangam.trading.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "ai_decisions")
public class AiDecisionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Instant timestamp;
    private String symbol;
    @Column(length = 8000)
    private String promptUsed;
    @Column(length = 8000)
    private String llmResponse;
    private String parsedAction;
    private BigDecimal parsedQuantity;
    private BigDecimal parsedLimitPrice;
    private BigDecimal parsedStopLoss;
    private BigDecimal parsedTakeProfit;
    private Integer confidence;
    private Boolean executed;
    private String executionTradeId;

    @PrePersist
    public void prePersist() {
        if (timestamp == null) {
            timestamp = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public String getSymbol() {
        return symbol;
    }

    public void setSymbol(String symbol) {
        this.symbol = symbol;
    }

    public String getPromptUsed() {
        return promptUsed;
    }

    public void setPromptUsed(String promptUsed) {
        this.promptUsed = promptUsed;
    }

    public String getLlmResponse() {
        return llmResponse;
    }

    public void setLlmResponse(String llmResponse) {
        this.llmResponse = llmResponse;
    }

    public String getParsedAction() {
        return parsedAction;
    }

    public void setParsedAction(String parsedAction) {
        this.parsedAction = parsedAction;
    }

    public BigDecimal getParsedQuantity() {
        return parsedQuantity;
    }

    public void setParsedQuantity(BigDecimal parsedQuantity) {
        this.parsedQuantity = parsedQuantity;
    }

    public BigDecimal getParsedLimitPrice() {
        return parsedLimitPrice;
    }

    public void setParsedLimitPrice(BigDecimal parsedLimitPrice) {
        this.parsedLimitPrice = parsedLimitPrice;
    }

    public BigDecimal getParsedStopLoss() {
        return parsedStopLoss;
    }

    public void setParsedStopLoss(BigDecimal parsedStopLoss) {
        this.parsedStopLoss = parsedStopLoss;
    }

    public BigDecimal getParsedTakeProfit() {
        return parsedTakeProfit;
    }

    public void setParsedTakeProfit(BigDecimal parsedTakeProfit) {
        this.parsedTakeProfit = parsedTakeProfit;
    }

    public Integer getConfidence() {
        return confidence;
    }

    public void setConfidence(Integer confidence) {
        this.confidence = confidence;
    }

    public Boolean getExecuted() {
        return executed;
    }

    public void setExecuted(Boolean executed) {
        this.executed = executed;
    }

    public String getExecutionTradeId() {
        return executionTradeId;
    }

    public void setExecutionTradeId(String executionTradeId) {
        this.executionTradeId = executionTradeId;
    }
}
