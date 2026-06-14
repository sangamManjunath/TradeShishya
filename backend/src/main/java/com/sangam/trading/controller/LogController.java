package com.sangam.trading.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/logs")
public class LogController {

    @GetMapping("/recent")
    public ResponseEntity<?> recent(@RequestParam(defaultValue = "100") int lines) {
        try {
            Path path = Paths.get("logs", "trading.log");
            if (!Files.exists(path)) {
                return ResponseEntity.ok(Collections.emptyList());
            }
            List<String> allLines = Files.readAllLines(path);
            int from = Math.max(0, allLines.size() - lines);
            return ResponseEntity.ok(allLines.subList(from, allLines.size()));
        } catch (IOException e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "Unable to read log file: " + e.getMessage()));
        }
    }
}
