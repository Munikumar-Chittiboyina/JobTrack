package com.jobtrack.backend.dto;

import com.jobtrack.backend.entity.ApplicationStatus;
import com.jobtrack.backend.entity.JobApplication;
import com.jobtrack.backend.entity.WorkMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record JobApplicationResponse(
        Long id,
        Long jobId,
        String companyName,
        String jobTitle,
        String location,
        WorkMode workMode,
        ApplicationStatus status,
        LocalDate appliedDate,
        String compensation,
        String jobUrl,
        String notes,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static JobApplicationResponse fromEntity(JobApplication entity) {
        return new JobApplicationResponse(
                entity.getId(),
                entity.getJob() != null ? entity.getJob().getId() : null,
                entity.getCompanyName(),
                entity.getJobTitle(),
                entity.getLocation(),
                entity.getWorkMode(),
                entity.getStatus(),
                entity.getAppliedDate(),
                entity.getCompensation(),
                entity.getJobUrl(),
                entity.getNotes(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
