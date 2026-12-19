package com.jobtrack.backend.controller;

import com.jobtrack.backend.dto.RecruiterAnalyticsResponse;
import com.jobtrack.backend.security.AuthenticatedRecruiter;
import com.jobtrack.backend.service.RecruiterAnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recruiter/analytics")
public class RecruiterAnalyticsController {

    private final RecruiterAnalyticsService analyticsService;

    public RecruiterAnalyticsController(RecruiterAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping
    public ResponseEntity<RecruiterAnalyticsResponse> getRecruiterAnalytics(
            @AuthenticationPrincipal AuthenticatedRecruiter currentRecruiter,
            @RequestParam(required = false, defaultValue = "6") Integer months
    ) {
        return ResponseEntity.ok(
                analyticsService.getRecruiterAnalytics(currentRecruiter.id(), months)
        );
    }
}
