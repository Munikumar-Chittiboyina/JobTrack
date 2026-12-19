package com.jobtrack.backend.dto;

import com.jobtrack.backend.entity.ApplicationStatus;
import com.jobtrack.backend.entity.WorkMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record JobApplicationRequest(
        @NotBlank(message = "Company name is required")
        @Size(max = 150, message = "Company name must be at most 150 characters")
        String companyName,

        @NotBlank(message = "Job title is required")
        @Size(max = 150, message = "Job title must be at most 150 characters")
        String jobTitle,

        @Size(max = 150, message = "Location must be at most 150 characters")
        String location,

        @NotNull(message = "Work mode is required")
        WorkMode workMode,

        @NotNull(message = "Status is required")
        ApplicationStatus status,

        @NotNull(message = "Applied date is required")
        LocalDate appliedDate,

        @Size(max = 100, message = "Compensation must be at most 100 characters")
        String compensation,

        @Size(max = 500, message = "Job URL must be at most 500 characters")
        @Pattern(
                regexp = "^$|^https?://.*",
                message = "Job URL must start with http:// or https://"
        )
        String jobUrl,

        @Size(max = 5000, message = "Notes must be at most 5000 characters")
        String notes
) {
}
