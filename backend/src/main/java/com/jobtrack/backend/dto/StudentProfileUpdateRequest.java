package com.jobtrack.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record StudentProfileUpdateRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 150, message = "Full name must not exceed 150 characters")
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Please enter a valid email address")
        @Size(max = 180, message = "Email must not exceed 180 characters")
        String email,

        @Size(max = 150, message = "Headline / title must not exceed 150 characters")
        String title,

        @Size(max = 150, message = "Target role must not exceed 150 characters")
        String targetRole,

        @Size(max = 150, message = "Preferred location must not exceed 150 characters")
        String preferredLocation,

        @Size(max = 120, message = "Availability must not exceed 120 characters")
        String availability,

        @Size(max = 2000, message = "Professional summary must not exceed 2000 characters")
        String bio,

        @Size(max = 30, message = "You can save up to 30 skills")
        List<@Size(max = 60, message = "Each skill must not exceed 60 characters") String> skills
) {
}
