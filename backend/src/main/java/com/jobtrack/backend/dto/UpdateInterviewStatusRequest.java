package com.jobtrack.backend.dto;

import com.jobtrack.backend.entity.InterviewStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateInterviewStatusRequest(
        @NotNull(message = "Interview status is required")
        InterviewStatus status
) {
}
