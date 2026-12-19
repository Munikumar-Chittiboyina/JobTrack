package com.jobtrack.backend.dto;

import com.jobtrack.backend.entity.InterviewMode;
import com.jobtrack.backend.entity.InterviewRound;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalTime;

public record InterviewRequest(
        @NotNull(message = "Applicant application is required")
        Long applicationId,

        @NotNull(message = "Interview round is required")
        InterviewRound interviewRound,

        @NotNull(message = "Interview date is required")
        LocalDate interviewDate,

        @NotNull(message = "Interview time is required")
        LocalTime interviewTime,

        @NotNull(message = "Interview mode is required")
        InterviewMode interviewMode,

        @Size(max = 500, message = "Meeting link must be at most 500 characters")
        @Pattern(
                regexp = "^$|^https?://.*",
                message = "Meeting link must start with http:// or https://"
        )
        String meetingLink,

        @Size(max = 255, message = "Location must be at most 255 characters")
        String location,

        @Size(max = 5000, message = "Instructions must be at most 5000 characters")
        String instructions
) {
}
