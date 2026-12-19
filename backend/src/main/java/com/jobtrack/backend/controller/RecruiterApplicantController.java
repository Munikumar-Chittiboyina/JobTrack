package com.jobtrack.backend.controller;

import com.jobtrack.backend.dto.ApplicantResponse;
import com.jobtrack.backend.dto.UpdateApplicantStatusRequest;
import com.jobtrack.backend.security.AuthenticatedRecruiter;
import com.jobtrack.backend.service.RecruiterApplicantService;
import com.jobtrack.backend.service.ResumeService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recruiter")
public class RecruiterApplicantController {

    private final RecruiterApplicantService applicantService;
    private final ResumeService resumeService;

    public RecruiterApplicantController(
            RecruiterApplicantService applicantService,
            ResumeService resumeService
    ) {
        this.applicantService = applicantService;
        this.resumeService = resumeService;
    }

    @GetMapping("/applicants")
    public ResponseEntity<List<ApplicantResponse>> getAllApplicants(
            @AuthenticationPrincipal AuthenticatedRecruiter currentRecruiter,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Boolean hasResume,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate appliedFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate appliedTo
    ) {
        return ResponseEntity.ok(
                applicantService.getApplicants(
                        currentRecruiter.id(),
                        jobId,
                        search,
                        status,
                        hasResume,
                        appliedFrom,
                        appliedTo
                )
        );
    }

    @GetMapping("/jobs/{jobId}/applicants")
    public ResponseEntity<List<ApplicantResponse>> getApplicantsForJob(
            @AuthenticationPrincipal AuthenticatedRecruiter currentRecruiter,
            @PathVariable Long jobId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Boolean hasResume,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate appliedFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate appliedTo
    ) {
        return ResponseEntity.ok(
                applicantService.getApplicants(
                        currentRecruiter.id(),
                        jobId,
                        search,
                        status,
                        hasResume,
                        appliedFrom,
                        appliedTo
                )
        );
    }

    @GetMapping("/applicants/{applicationId}")
    public ResponseEntity<ApplicantResponse> getApplicantById(
            @AuthenticationPrincipal AuthenticatedRecruiter currentRecruiter,
            @PathVariable Long applicationId
    ) {
        return ResponseEntity.ok(
                applicantService.getApplicantById(currentRecruiter.id(), applicationId)
        );
    }

    @GetMapping("/applicants/{applicationId}/resume")
    public ResponseEntity<Resource> getApplicantResume(
            @AuthenticationPrincipal AuthenticatedRecruiter currentRecruiter,
            @PathVariable Long applicationId,
            @RequestParam(defaultValue = "false") boolean download
    ) {
        ResumeService.ResumeDownload resume =
                resumeService.getApplicantResumeForRecruiter(currentRecruiter.id(), applicationId);
        ContentDisposition disposition = (download
                ? ContentDisposition.attachment()
                : ContentDisposition.inline())
                .filename(resume.fileName())
                .build();

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(resume.resource());
    }

    @PatchMapping("/applicants/{applicationId}/status")
    public ResponseEntity<ApplicantResponse> updateApplicantStatus(
            @AuthenticationPrincipal AuthenticatedRecruiter currentRecruiter,
            @PathVariable Long applicationId,
            @Valid @RequestBody UpdateApplicantStatusRequest request
    ) {
        return ResponseEntity.ok(
                applicantService.updateApplicantStatus(
                        currentRecruiter.id(),
                        applicationId,
                        request
                )
        );
    }
}
