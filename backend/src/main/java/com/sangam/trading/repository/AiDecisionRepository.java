package com.sangam.trading.repository;

import com.sangam.trading.entity.AiDecisionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AiDecisionRepository extends JpaRepository<AiDecisionEntity, Long> {
    List<AiDecisionEntity> findTop5ByOrderByTimestampDesc();

    Optional<AiDecisionEntity> findFirstByExecutedFalseOrderByTimestampDesc();
}
