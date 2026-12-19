package com.jobtrack.backend.service;

import com.jobtrack.backend.dto.JobRequest;
import com.jobtrack.backend.dto.JobResponse;
import com.jobtrack.backend.entity.Job;
import com.jobtrack.backend.entity.JobStatus;
import com.jobtrack.backend.entity.JobType;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.WorkMode;
import com.jobtrack.backend.exception.ResourceConflictException;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.repository.JobApplicationRepository;
import com.jobtrack.backend.repository.JobRepository;
import com.jobtrack.backend.repository.RecruiterRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobService {

    private final JobRepository jobRepository;
    private final RecruiterRepository recruiterRepository;
    private final JobApplicationRepository jobApplicationRepository;

    public JobService(
            JobRepository jobRepository,
            RecruiterRepository recruiterRepository,
            JobApplicationRepository jobApplicationRepository
    ) {
        this.jobRepository = jobRepository;
        this.recruiterRepository = recruiterRepository;
        this.jobApplicationRepository = jobApplicationRepository;
    }

    @Transactional
    public JobResponse createJob(Long recruiterId, JobRequest request) {
        Recruiter recruiter = recruiterRepository.findById(recruiterId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Recruiter account not found with id: " + recruiterId
                ));

        Job job = new Job();
        job.setRecruiter(recruiter);
        applyRequest(job, request);
        job.setStatus(request.status() != null ? request.status() : JobStatus.DRAFT);

        Job saved = jobRepository.save(job);
        return JobResponse.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public List<JobResponse> getRecruiterJobs(Long recruiterId, String search, String statusParam) {
        String normalizedSearch = normalizeBlankToNull(search);
        JobStatus status = isAllOrBlank(statusParam) ? null : JobStatus.fromValue(statusParam);

        List<Job> jobs = (normalizedSearch == null && status == null)
                ? jobRepository.findByRecruiterIdOrderByCreatedAtDesc(recruiterId)
                : jobRepository.searchRecruiterJobs(recruiterId, normalizedSearch, status);

        return jobs.stream()
                .map(JobResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public JobResponse getRecruiterJobById(Long recruiterId, Long jobId) {
        return JobResponse.fromEntity(findOwnedJobOrThrow(recruiterId, jobId));
    }

    @Transactional
    public JobResponse updateJob(Long recruiterId, Long jobId, JobRequest request) {
        Job existing = findOwnedJobOrThrow(recruiterId, jobId);
        applyRequest(existing, request);
        if (request.status() != null) {
            existing.setStatus(request.status());
        }
        return JobResponse.fromEntity(jobRepository.save(existing));
    }

    @Transactional
    public void deleteJob(Long recruiterId, Long jobId) {
        Job existing = findOwnedJobOrThrow(recruiterId, jobId);
        if (jobApplicationRepository.existsByJobId(existing.getId())) {
            throw new ResourceConflictException(
                    "This job posting cannot be deleted because it has existing applications. "
                            + "Close the job posting instead."
            );
        }
        jobRepository.delete(existing);
    }

    @Transactional
    public JobResponse publishJob(Long recruiterId, Long jobId) {
        Job existing = findOwnedJobOrThrow(recruiterId, jobId);
        existing.setStatus(JobStatus.PUBLISHED);
        return JobResponse.fromEntity(jobRepository.save(existing));
    }

    @Transactional
    public JobResponse closeJob(Long recruiterId, Long jobId) {
        Job existing = findOwnedJobOrThrow(recruiterId, jobId);
        existing.setStatus(JobStatus.CLOSED);
        return JobResponse.fromEntity(jobRepository.save(existing));
    }

    @Transactional(readOnly = true)
    public List<JobResponse> getPublishedJobs(
            String search,
            String jobTypeParam,
            String workModeParam
    ) {
        String normalizedSearch = normalizeBlankToNull(search);
        JobType jobType = isAllOrBlank(jobTypeParam) ? null : JobType.fromValue(jobTypeParam);
        WorkMode workMode = isAllOrBlank(workModeParam) ? null : WorkMode.fromValue(workModeParam);

        List<Job> jobs = (normalizedSearch == null && jobType == null && workMode == null)
                ? jobRepository.findByStatusOrderByCreatedAtDesc(JobStatus.PUBLISHED)
                : jobRepository.searchPublishedJobs(normalizedSearch, jobType, workMode);

        return jobs.stream()
                .map(JobResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public JobResponse getPublishedJobById(Long jobId) {
        Job job = jobRepository.findByIdAndStatus(jobId, JobStatus.PUBLISHED)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Published job not found with id: " + jobId
                ));
        return JobResponse.fromEntity(job);
    }

    private Job findOwnedJobOrThrow(Long recruiterId, Long jobId) {
        return jobRepository.findByIdAndRecruiterId(jobId, recruiterId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Job posting not found with id: " + jobId
                ));
    }

    private void applyRequest(Job job, JobRequest request) {
        job.setJobTitle(request.jobTitle().trim());
        job.setCompanyName(request.companyName().trim());
        job.setLocation(normalizeBlankToNull(request.location()));
        job.setWorkMode(request.workMode());
        job.setJobType(request.jobType());
        job.setExperienceRequired(normalizeBlankToNull(request.experienceRequired()));
        job.setSalaryRange(normalizeBlankToNull(request.salaryRange()));
        job.setJobDescription(request.jobDescription().trim());
        job.setRequiredSkills(normalizeBlankToNull(request.requiredSkills()));
        job.setApplicationDeadline(request.applicationDeadline());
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
