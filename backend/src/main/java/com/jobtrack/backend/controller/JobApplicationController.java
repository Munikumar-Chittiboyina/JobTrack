package com.jobtrack.backend.controller;

import com.jobtrack.backend.dto.JobApplicationRequest;
import com.jobtrack.backend.dto.JobApplicationResponse;
import com.jobtrack.backend.security.AuthenticatedStudent;
import com.jobtrack.backend.service.JobApplicationService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/applications")
public class JobApplicationController {

    private final JobApplicationService service;

    public JobApplicationController(JobApplicationService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<JobApplicationResponse>> getAllApplications(
            @AuthenticationPrincipal AuthenticatedStudent currentStudent,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status
    ) {
        return ResponseEntity.ok(service.getAllApplications(currentStudent.id(), search, status));
    }

    @GetMapping("/{id}")
    public ResponseEntity<JobApplicationResponse> getApplicationById(
            @AuthenticationPrincipal AuthenticatedStudent currentStudent,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(service.getApplicationById(currentStudent.id(), id));
    }

    @PostMapping
    public ResponseEntity<JobApplicationResponse> createApplication(
            @AuthenticationPrincipal AuthenticatedStudent currentStudent,
            @Valid @RequestBody JobApplicationRequest request
    ) {
        JobApplicationResponse created = service.createApplication(currentStudent.id(), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<JobApplicationResponse> updateApplication(
            @AuthenticationPrincipal AuthenticatedStudent currentStudent,
            @PathVariable Long id,
            @Valid @RequestBody JobApplicationRequest request
    ) {
        return ResponseEntity.ok(service.updateApplication(currentStudent.id(), id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteApplication(
            @AuthenticationPrincipal AuthenticatedStudent currentStudent,
            @PathVariable Long id
    ) {
        service.deleteApplication(currentStudent.id(), id);
        return ResponseEntity.noContent().build();
    }
}
