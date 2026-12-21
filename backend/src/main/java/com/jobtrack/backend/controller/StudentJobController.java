package com.jobtrack.backend.controller;

import com.jobtrack.backend.dto.JobApplicationResponse;
import com.jobtrack.backend.dto.JobResponse;
import com.jobtrack.backend.dto.RecommendedJobResponse;
import com.jobtrack.backend.security.AuthenticatedStudent;
import com.jobtrack.backend.service.JobApplicationService;
import com.jobtrack.backend.service.JobRecommendationService;
import com.jobtrack.backend.service.JobService;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/jobs")
public class StudentJobController {

    private final JobService jobService;
    private final JobApplicationService jobApplicationService;
    private final JobRecommendationService jobRecommendationService;

    public StudentJobController(
            JobService jobService,
            JobApplicationService jobApplicationService,
            JobRecommendationService jobRecommendationService
    ) {
        this.jobService = jobService;
        this.jobApplicationService = jobApplicationService;
        this.jobRecommendationService = jobRecommendationService;
    }

    @GetMapping
    public ResponseEntity<List<JobResponse>> getPublishedJobs(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String jobType,
            @RequestParam(required = false) String workMode
    ) {
        return ResponseEntity.ok(jobService.getPublishedJobs(search, jobType, workMode));
    }

    @GetMapping("/recommended")
    public ResponseEntity<List<RecommendedJobResponse>> getRecommendedJobs(
            @AuthenticationPrincipal AuthenticatedStudent currentStudent
    ) {
        return ResponseEntity.ok(jobRecommendationService.getRecommendedJobs(currentStudent.id()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<JobResponse> getPublishedJobById(@PathVariable Long id) {
        return ResponseEntity.ok(jobService.getPublishedJobById(id));
    }

    @PostMapping("/{jobId}/apply")
    public ResponseEntity<JobApplicationResponse> applyToJob(
            @AuthenticationPrincipal AuthenticatedStudent currentStudent,
            @PathVariable Long jobId
    ) {
        JobApplicationResponse created =
                jobApplicationService.applyToJob(currentStudent.id(), jobId);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/applications/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }
}
