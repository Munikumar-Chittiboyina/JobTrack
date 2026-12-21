package com.jobtrack.backend.service;

import com.jobtrack.backend.dto.StudentProfileUpdateRequest;
import com.jobtrack.backend.dto.StudentResponse;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.exception.DuplicateEmailException;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.repository.StudentRepository;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StudentProfileService {

    private static final int MAX_SKILLS_COLUMN_LENGTH = 1000;

    private final StudentRepository studentRepository;

    public StudentProfileService(StudentRepository studentRepository) {
        this.studentRepository = studentRepository;
    }

    @Transactional(readOnly = true)
    public StudentResponse getProfile(Long studentId) {
        Student student = findStudentOrThrow(studentId);
        return StudentResponse.fromEntity(student);
    }

    @Transactional
    public StudentResponse updateProfile(Long studentId, StudentProfileUpdateRequest request) {
        Student student = findStudentOrThrow(studentId);

        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (!normalizedEmail.equalsIgnoreCase(student.getEmail())
                && studentRepository.existsByEmailIgnoreCaseAndIdNot(normalizedEmail, studentId)) {
            throw new DuplicateEmailException(
                    "Another student account already uses email '" + normalizedEmail + "'"
            );
        }

        student.setFullName(request.fullName().trim());
        student.setEmail(normalizedEmail);
        student.setTitle(normalizeBlankToNull(request.title()));
        student.setTargetRole(normalizeBlankToNull(request.targetRole()));
        student.setPreferredLocation(normalizeBlankToNull(request.preferredLocation()));
        student.setAvailability(normalizeBlankToNull(request.availability()));
        student.setBio(normalizeBlankToNull(request.bio()));
        student.setSkills(serializeSkills(request.skills()));

        Student saved = studentRepository.save(student);
        return StudentResponse.fromEntity(saved);
    }

    private Student findStudentOrThrow(Long studentId) {
        return studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student account not found"));
    }

    private String normalizeBlankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String serializeSkills(List<String> rawSkills) {
        if (rawSkills == null || rawSkills.isEmpty()) {
            return null;
        }
        Set<String> seenLower = new LinkedHashSet<>();
        List<String> cleaned = new ArrayList<>();
        for (String skill : rawSkills) {
            if (skill == null) {
                continue;
            }
            // Split defensively in case a caller sends comma-separated entries inside a list element
            for (String part : skill.split(",")) {
                String trimmed = part.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                String key = trimmed.toLowerCase(Locale.ROOT);
                if (seenLower.add(key)) {
                    cleaned.add(trimmed);
                }
            }
        }
        if (cleaned.isEmpty()) {
            return null;
        }
        String joined = String.join(", ", cleaned);
        if (joined.length() > MAX_SKILLS_COLUMN_LENGTH) {
            throw new IllegalArgumentException(
                    "Combined skills text must not exceed " + MAX_SKILLS_COLUMN_LENGTH + " characters"
            );
        }
        return joined;
    }
}
