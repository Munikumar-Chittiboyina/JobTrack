package com.jobtrack.backend.dto;

import com.jobtrack.backend.entity.Job;
import com.jobtrack.backend.entity.JobStatus;
import com.jobtrack.backend.entity.JobType;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.WorkMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record JobResponse(
        Long id,
        String jobTitle,
        String companyName,
        String location,
        WorkMode workMode,
        JobType jobType,
        String experienceRequired,
        String salaryRange,
        String jobDescription,
        String requiredSkills,
        LocalDate applicationDeadline,
        JobStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Long recruiterId,
        String recruiterName,
        String recruiterDesignation
) {

    public static JobResponse fromEntity(Job job) {
        Recruiter recruiter = job.getRecruiter();
        return new JobResponse(
                job.getId(),
                job.getJobTitle(),
                job.getCompanyName(),
                job.getLocation(),
                job.getWorkMode(),
                job.getJobType(),
                job.getExperienceRequired(),
                job.getSalaryRange(),
                job.getJobDescription(),
                job.getRequiredSkills(),
                job.getApplicationDeadline(),
                job.getStatus(),
                job.getCreatedAt(),
                job.getUpdatedAt(),
                recruiter != null ? recruiter.getId() : null,
                recruiter != null ? recruiter.getFullName() : null,
                recruiter != null ? recruiter.getDesignation() : null
        );
    }
}
