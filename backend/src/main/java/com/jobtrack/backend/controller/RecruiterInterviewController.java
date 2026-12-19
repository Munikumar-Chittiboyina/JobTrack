package com.jobtrack.backend.controller;

import com.jobtrack.backend.dto.InterviewRequest;
import com.jobtrack.backend.dto.InterviewResponse;
import com.jobtrack.backend.dto.UpdateInterviewRequest;
import com.jobtrack.backend.dto.UpdateInterviewStatusRequest;
import com.jobtrack.backend.security.AuthenticatedRecruiter;
import com.jobtrack.backend.service.InterviewService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/recruiter/interviews")
public class RecruiterInterviewController {

    private final InterviewService interviewService;

    public RecruiterInterviewController(InterviewService interviewService) {
        this.interviewService = interviewService;
    }

    @PostMapping
    public ResponseEntity<InterviewResponse> scheduleInterview(
            @AuthenticationPrincipal AuthenticatedRecruiter currentRecruiter,
            @Valid @RequestBody InterviewRequest request
    ) {
        InterviewResponse created =
                interviewService.scheduleInterview(currentRecruiter.id(), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    public ResponseEntity<List<InterviewResponse>> getMyInterviews(
            @AuthenticationPrincipal AuthenticatedRecruiter currentRecruiter
    ) {
        return ResponseEntity.ok(interviewService.getRecruiterInterviews(currentRecruiter.id()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<InterviewResponse> updateInterview(
            @AuthenticationPrincipal AuthenticatedRecruiter currentRecruiter,
            @PathVariable Long id,
            @Valid @RequestBody UpdateInterviewRequest request
    ) {
        return ResponseEntity.ok(
                interviewService.updateInterview(currentRecruiter.id(), id, request)
        );
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<InterviewResponse> cancelInterview(
            @AuthenticationPrincipal AuthenticatedRecruiter currentRecruiter,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(interviewService.cancelInterview(currentRecruiter.id(), id));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<InterviewResponse> updateInterviewStatus(
            @AuthenticationPrincipal AuthenticatedRecruiter currentRecruiter,
            @PathVariable Long id,
            @Valid @RequestBody UpdateInterviewStatusRequest request
    ) {
        return ResponseEntity.ok(
                interviewService.updateInterviewStatus(currentRecruiter.id(), id, request)
        );
    }
}
