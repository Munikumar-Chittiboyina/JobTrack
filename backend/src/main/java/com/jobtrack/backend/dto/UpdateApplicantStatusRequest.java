package com.jobtrack.backend.dto;

import com.jobtrack.backend.entity.ApplicationStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateApplicantStatusRequest(
        @NotNull(message = "Status is required")
        ApplicationStatus status
) {
}
