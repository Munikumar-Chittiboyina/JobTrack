package com.jobtrack.backend.controller;

import java.sql.Connection;
import java.util.Map;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private static final Logger log = LoggerFactory.getLogger(HealthController.class);
    private static final int DB_VALIDATION_TIMEOUT_SECONDS = 2;

    private final DataSource dataSource;

    public HealthController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @GetMapping
    public ResponseEntity<Map<String, String>> health() {
        if (isDatabaseUp()) {
            return ResponseEntity.ok(Map.of(
                    "status", "UP",
                    "service", "JobTrack API",
                    "database", "UP"
            ));
        }

        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                "status", "DOWN",
                "service", "JobTrack API",
                "database", "DOWN"
        ));
    }

    private boolean isDatabaseUp() {
        try (Connection connection = dataSource.getConnection()) {
            return connection != null && connection.isValid(DB_VALIDATION_TIMEOUT_SECONDS);
        } catch (Exception ex) {
            // Log only exception class name; never expose credentials, JDBC URLs, or internal details.
            log.warn("Database health check failed (reason={})", ex.getClass().getSimpleName());
            return false;
        }
    }
}
