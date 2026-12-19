package com.jobtrack.backend.dto;

import com.jobtrack.backend.entity.Recruiter;
import java.time.LocalDateTime;

public record RecruiterResponse(
        Long id,
        String fullName,
        String email,
        String companyName,
        String designation,
        LocalDateTime createdAt
) {

    public static RecruiterResponse fromEntity(Recruiter recruiter) {
        return new RecruiterResponse(
                recruiter.getId(),
                recruiter.getFullName(),
                recruiter.getEmail(),
                recruiter.getCompanyName(),
                recruiter.getDesignation(),
                recruiter.getCreatedAt()
        );
    }
}
