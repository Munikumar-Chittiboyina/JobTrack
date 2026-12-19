package com.jobtrack.backend.service;

import com.jobtrack.backend.dto.ApplicantResponse;
import com.jobtrack.backend.dto.UpdateApplicantStatusRequest;
import com.jobtrack.backend.entity.ApplicationStatus;
import com.jobtrack.backend.entity.JobApplication;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.repository.JobApplicationRepository;
import com.jobtrack.backend.repository.JobRepository;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecruiterApplicantService {

    private static final int MAX_SEARCH_LENGTH = 150;

    private static final Set<ApplicationStatus> RECRUITER_ALLOWED_STATUSES = EnumSet.of(
            ApplicationStatus.APPLIED,
            ApplicationStatus.SHORTLISTED,
            ApplicationStatus.INTERVIEW,
            ApplicationStatus.SELECTED,
            ApplicationStatus.REJECTED
    );

    private final JobApplicationRepository applicationRepository;
    private final JobRepository jobRepository;

    public RecruiterApplicantService(
            JobApplicationRepository applicationRepository,
            JobRepository jobRepository
    ) {
        this.applicationRepository = applicationRepository;
        this.jobRepository = jobRepository;
    }

    @Transactional(readOnly = true)
    public List<ApplicantResponse> getApplicants(
            Long recruiterId,
            Long jobId,
            String search,
            String statusParam
    ) {
        return getApplicants(recruiterId, jobId, search, statusParam, null, null, null);
    }

    @Transactional(readOnly = true)
    public List<ApplicantResponse> getApplicants(
            Long recruiterId,
            Long jobId,
            String search,
            String statusParam,
            Boolean hasResume,
            LocalDate appliedFrom,
            LocalDate appliedTo
    ) {
        if (jobId != null) {
            jobRepository.findByIdAndRecruiterId(jobId, recruiterId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Job posting not found with id: " + jobId
                    ));
        }

        String normalizedSearch = normalizeBlankToNull(search);
        if (normalizedSearch != null && normalizedSearch.length() > MAX_SEARCH_LENGTH) {
            throw new IllegalArgumentException(
                    "Search query must not exceed " + MAX_SEARCH_LENGTH + " characters"
            );
        }

        ApplicationStatus status = isAllOrBlank(statusParam)
                ? null
                : ApplicationStatus.fromValue(statusParam);
        if (status != null && !RECRUITER_ALLOWED_STATUSES.contains(status)) {
            throw new IllegalArgumentException(
                    "Invalid recruiter status '" + status
                            + "'. Allowed values: ALL, APPLIED, SHORTLISTED, INTERVIEW, SELECTED, REJECTED"
            );
        }

        if (appliedFrom != null && appliedTo != null && appliedFrom.isAfter(appliedTo)) {
            throw new IllegalArgumentException(
                    "appliedFrom date cannot be after appliedTo date"
            );
        }

        return applicationRepository
                .findApplicantsForRecruiter(
                        recruiterId,
                        jobId,
                        normalizedSearch,
                        status,
                        hasResume,
                        appliedFrom,
                        appliedTo
                )
                .stream()
                .map(ApplicantResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public ApplicantResponse getApplicantById(Long recruiterId, Long applicationId) {
        JobApplication application = findOwnedApplicationOrThrow(recruiterId, applicationId);
        return ApplicantResponse.fromEntity(application);
    }

    @Transactional
    public ApplicantResponse updateApplicantStatus(
            Long recruiterId,
            Long applicationId,
            UpdateApplicantStatusRequest request
    ) {
        ApplicationStatus nextStatus = request.status();
        if (!RECRUITER_ALLOWED_STATUSES.contains(nextStatus)) {
            throw new IllegalArgumentException(
                    "Invalid recruiter status '" + nextStatus
                            + "'. Allowed values: APPLIED, SHORTLISTED, INTERVIEW, SELECTED, REJECTED"
            );
        }

        JobApplication application = findOwnedApplicationOrThrow(recruiterId, applicationId);
        application.setStatus(nextStatus);
        JobApplication saved = applicationRepository.save(application);
        return ApplicantResponse.fromEntity(saved);
    }

    private JobApplication findOwnedApplicationOrThrow(Long recruiterId, Long applicationId) {
        return applicationRepository.findByIdAndJobRecruiterId(applicationId, recruiterId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Applicant application not found with id: " + applicationId
                ));
    }

    private boolean isAllOrBlank(String value) {
        return value == null || value.isBlank() || value.trim().equalsIgnoreCase("ALL");
    }

    private String normalizeBlankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
