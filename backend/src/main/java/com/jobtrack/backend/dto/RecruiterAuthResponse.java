package com.jobtrack.backend.dto;

import com.jobtrack.backend.entity.UserRole;

public record RecruiterAuthResponse(
        String token,
        String tokenType,
        long expiresIn,
        UserRole role,
        RecruiterResponse recruiter
) {
    public static RecruiterAuthResponse of(
            String token,
            long expiresIn,
            RecruiterResponse recruiter
    ) {
        return new RecruiterAuthResponse(token, "Bearer", expiresIn, UserRole.RECRUITER, recruiter);
    }
}
