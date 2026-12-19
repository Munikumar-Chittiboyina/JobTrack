package com.jobtrack.backend.dto;

import com.jobtrack.backend.entity.JobStatus;
import com.jobtrack.backend.entity.JobType;
import com.jobtrack.backend.entity.WorkMode;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record JobRequest(
        @NotBlank(message = "Job title is required")
        @Size(max = 150, message = "Job title must be at most 150 characters")
        String jobTitle,

        @NotBlank(message = "Company name is required")
        @Size(max = 150, message = "Company name must be at most 150 characters")
        String companyName,

        @Size(max = 150, message = "Location must be at most 150 characters")
        String location,

        @NotNull(message = "Work mode is required")
        WorkMode workMode,

        @NotNull(message = "Job type is required")
        JobType jobType,

        @Size(max = 100, message = "Experience required must be at most 100 characters")
        String experienceRequired,

        @Size(max = 100, message = "Salary range must be at most 100 characters")
        String salaryRange,

        @NotBlank(message = "Job description is required")
        @Size(max = 10000, message = "Job description must be at most 10000 characters")
        String jobDescription,

        @Size(max = 1000, message = "Required skills must be at most 1000 characters")
        String requiredSkills,

        @FutureOrPresent(message = "Application deadline cannot be in the past")
        LocalDate applicationDeadline,

        JobStatus status
) {
}
