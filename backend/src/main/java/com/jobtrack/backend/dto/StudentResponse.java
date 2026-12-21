package com.jobtrack.backend.dto;

import com.jobtrack.backend.entity.Student;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

public record StudentResponse(
        Long id,
        String fullName,
        String email,
        LocalDateTime createdAt,
        boolean hasResume,
        String resumeFileName,
        LocalDateTime resumeUploadedAt,
        String title,
        String targetRole,
        String preferredLocation,
        String availability,
        String bio,
        List<String> skills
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
                hasResume ? student.getResumeUploadedAt() : null,
                student.getTitle(),
                student.getTargetRole(),
                student.getPreferredLocation(),
                student.getAvailability(),
                student.getBio(),
                parseSkills(student.getSkills())
        );
    }

    public static List<String> parseSkills(String rawSkills) {
        if (rawSkills == null || rawSkills.isBlank()) {
            return List.of();
        }
        return Arrays.stream(rawSkills.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
