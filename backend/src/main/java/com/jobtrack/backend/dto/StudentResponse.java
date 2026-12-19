package com.jobtrack.backend.dto;

import com.jobtrack.backend.entity.Student;
import java.time.LocalDateTime;

public record StudentResponse(
        Long id,
        String fullName,
        String email,
        LocalDateTime createdAt,
        boolean hasResume,
        String resumeFileName,
        LocalDateTime resumeUploadedAt
) {

    public static StudentResponse fromEntity(Student student) {
        boolean hasResume = student.getResumeStorageKey() != null
                && !student.getResumeStorageKey().isBlank();
        return new StudentResponse(
                student.getId(),
                student.getFullName(),
                student.getEmail(),
                student.getCreatedAt(),
                hasResume,
                hasResume ? student.getResumeFileName() : null,
                hasResume ? student.getResumeUploadedAt() : null
        );
    }
}
