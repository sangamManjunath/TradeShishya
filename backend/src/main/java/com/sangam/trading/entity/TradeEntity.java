package com.sangam.trading.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "trades")
public class TradeEntity {

    @Id
    private String id;

    private Instant timestamp;
    private String symbol;
    private String action;
    private BigDecimal quantity;
    private BigDecimal price;
    private BigDecimal limitPrice;
    private BigDecimal stopLoss;
    private BigDecimal takeProfit;
    private String status;
    @Column(length = 4000)
    private String aiReasoning;
    private Integer llmConfidence;
    private BigDecimal pnlRealized;

    @PrePersist
    public void prePersist() {
        if (timestamp == null) {
            timestamp = Instant.now();
        }
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public BigDecimal getLimitPrice() { return limitPrice; }
    public void setLimitPrice(BigDecimal limitPrice) { this.limitPrice = limitPrice; }
    public BigDecimal getStopLoss() { return stopLoss; }
    public void setStopLoss(BigDecimal stopLoss) { this.stopLoss = stopLoss; }
    public BigDecimal getTakeProfit() { return takeProfit; }
    public void setTakeProfit(BigDecimal takeProfit) { this.takeProfit = takeProfit; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getAiReasoning() { return aiReasoning; }
    public void setAiReasoning(String aiReasoning) { this.aiReasoning = aiReasoning; }
    public Integer getLlmConfidence() { return llmConfidence; }
    public void setLlmConfidence(Integer llmConfidence) { this.llmConfidence = llmConfidence; }
    public BigDecimal getPnlRealized() { return pnlRealized; }
    public void setPnlRealized(BigDecimal pnlRealized) { this.pnlRealized = pnlRealized; }
}
