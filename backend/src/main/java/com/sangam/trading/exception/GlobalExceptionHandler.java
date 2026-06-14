package com.sangam.trading.exception;

import com.sangam.trading.client.Trading212ApiException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.util.Map;

@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(Trading212ApiException.class)
    public ResponseEntity<Map<String, Object>> handleTrading212(Trading212ApiException e) {
        return ResponseEntity.status(e.getStatus()).body(Map.of(
                "error", "Trading 212 API error",
                "status", e.getStatus(),
                "message", e.getMessage()
        ));
    }
}
