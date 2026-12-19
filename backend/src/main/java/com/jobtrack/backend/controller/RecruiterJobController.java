package com.jobtrack.backend.controller;

import com.jobtrack.backend.dto.JobRequest;
import com.jobtrack.backend.dto.JobResponse;
import com.jobtrack.backend.security.AuthenticatedRecruiter;
import com.jobtrack.backend.service.JobService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/recruiter/jobs")
public class RecruiterJobController {

    private final JobService jobService;

    public RecruiterJobController(JobService jobService) {
        this.jobService = jobService;
    }

    @PostMapping
    public ResponseEntity<JobResponse> createJob(
            @AuthenticationPrincipal AuthenticatedRecruiter currentRecruiter,
            @Valid @RequestBody JobRequest request
    ) {
        JobResponse created = jobService.createJob(currentRecruiter.id(), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    public ResponseEntity<List<JobResponse>> getMyJobs(
            @AuthenticationPrincipal AuthenticatedRecruiter currentRecruiter,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status
    ) {
        return ResponseEntity.ok(
                jobService.getRecruiterJobs(currentRecruiter.id(), search, status)
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<JobResponse> getMyJobById(
            @AuthenticationPrincipal AuthenticatedRecruiter currentRecruiter,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(jobService.getRecruiterJobById(currentRecruiter.id(), id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<JobResponse> updateJob(
            @AuthenticationPrincipal AuthenticatedRecruiter currentRecruiter,
            @PathVariable Long id,
            @Valid @RequestBody JobRequest request
    ) {
        return ResponseEntity.ok(jobService.updateJob(currentRecruiter.id(), id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteJob(
            @AuthenticationPrincipal AuthenticatedRecruiter currentRecruiter,
            @PathVariable Long id
    ) {
        jobService.deleteJob(currentRecruiter.id(), id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/publish")
    public ResponseEntity<JobResponse> publishJob(
            @AuthenticationPrincipal AuthenticatedRecruiter currentRecruiter,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(jobService.publishJob(currentRecruiter.id(), id));
    }

    @PatchMapping("/{id}/close")
    public ResponseEntity<JobResponse> closeJob(
            @AuthenticationPrincipal AuthenticatedRecruiter currentRecruiter,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(jobService.closeJob(currentRecruiter.id(), id));
    }
}
