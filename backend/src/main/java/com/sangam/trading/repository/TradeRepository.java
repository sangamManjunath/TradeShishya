package com.sangam.trading.repository;

import com.sangam.trading.entity.TradeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface TradeRepository extends JpaRepository<TradeEntity, String> {
    List<TradeEntity> findByTimestampBetweenOrderByTimestampDesc(Instant from, Instant to);
}
