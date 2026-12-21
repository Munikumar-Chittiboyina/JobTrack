package com.jobtrack.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jobtrack.backend.dto.StudentProfileUpdateRequest;
import com.jobtrack.backend.dto.StudentResponse;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.exception.DuplicateEmailException;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.repository.StudentRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StudentProfileServiceTest {

    @Mock
    private StudentRepository studentRepository;

    @InjectMocks
    private StudentProfileService studentProfileService;

    private Student student(Long id, String name, String email) {
        Student s = new Student();
        s.setId(id);
        s.setFullName(name);
        s.setEmail(email);
        s.setPassword("$2a$10$hash");
        s.setCreatedAt(LocalDateTime.of(2026, 12, 20, 10, 0));
        return s;
    }

    @Test
    void getProfile_keepsTwoStudentsCompletelySeparate() {
        Student sravani = student(1L, "Sravani", "sravani@example.com");
        sravani.setTargetRole("Java Backend Developer");
        sravani.setPreferredLocation("Hyderabad");
        sravani.setSkills("Java, Spring Boot, MySQL");
        sravani.setAvailability("Immediate");
        sravani.setBio("Backend specialist");

        Student munikumar = student(2L, "Munikumar", "munikumar@example.com");
        munikumar.setTargetRole("Frontend Engineer");
        munikumar.setPreferredLocation("Bengaluru");
        munikumar.setSkills("React, JavaScript, CSS");
        munikumar.setAvailability("30 days");
        munikumar.setBio("UI specialist");

        when(studentRepository.findById(1L)).thenReturn(Optional.of(sravani));
        when(studentRepository.findById(2L)).thenReturn(Optional.of(munikumar));

        StudentResponse first = studentProfileService.getProfile(1L);
        StudentResponse second = studentProfileService.getProfile(2L);

        assertEquals(1L, first.id());
        assertEquals("Sravani", first.fullName());
        assertEquals("Java Backend Developer", first.targetRole());
        assertEquals("Hyderabad", first.preferredLocation());
        assertEquals(List.of("Java", "Spring Boot", "MySQL"), first.skills());

        assertEquals(2L, second.id());
        assertEquals("Munikumar", second.fullName());
        assertEquals("Frontend Engineer", second.targetRole());
        assertEquals("Bengaluru", second.preferredLocation());
        assertEquals(List.of("React", "JavaScript", "CSS"), second.skills());
    }

    @Test
    void updateProfile_persistsTrimmedNormalizedFieldsAndDeduplicatesSkills() {
        Student sravani = student(1L, "Sravani", "sravani@example.com");
        Student munikumar = student(2L, "Munikumar", "munikumar@example.com");
        munikumar.setTargetRole("Data Analyst");

        when(studentRepository.findById(1L)).thenReturn(Optional.of(sravani));
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

        StudentProfileUpdateRequest request = new StudentProfileUpdateRequest(
                "  Sravani Reddy  ",
                "  SRAVANI@EXAMPLE.COM  ",
                "  Full Stack Engineer  ",
                "  Software Engineer  ",
                "  Hyderabad  ",
                "  15 days  ",
                "  Building clean APIs.  ",
                List.of("React", "java, React", "  Spring Boot  ", " ")
        );

        StudentResponse updated = studentProfileService.updateProfile(1L, request);

        assertEquals("Sravani Reddy", updated.fullName());
        assertEquals("sravani@example.com", updated.email());
        assertEquals("Full Stack Engineer", updated.title());
        assertEquals("Software Engineer", updated.targetRole());
        assertEquals("Hyderabad", updated.preferredLocation());
        assertEquals("15 days", updated.availability());
        assertEquals("Building clean APIs.", updated.bio());
        assertEquals(List.of("React", "java", "Spring Boot"), updated.skills());
        assertEquals("Data Analyst", munikumar.getTargetRole());
        verify(studentRepository).save(sravani);
    }

    @Test
    void updateProfile_whenChangingEmailToAnotherStudentsEmail_throwsDuplicateEmail() {
        Student sravani = student(1L, "Sravani", "sravani@example.com");
        when(studentRepository.findById(1L)).thenReturn(Optional.of(sravani));
        when(studentRepository.existsByEmailIgnoreCaseAndIdNot("munikumar@example.com", 1L))
                .thenReturn(true);

        StudentProfileUpdateRequest request = new StudentProfileUpdateRequest(
                "Sravani", "munikumar@example.com", null, null, null, null, null, List.of()
        );

        assertThrows(DuplicateEmailException.class, () -> studentProfileService.updateProfile(1L, request));
    }

    @Test
    void updateProfile_clearingOptionalFields_savesNullAndEmptySkillsList() {
        Student sravani = student(1L, "Sravani", "sravani@example.com");
        sravani.setSkills("Java");
        sravani.setBio("Old bio");
        when(studentRepository.findById(1L)).thenReturn(Optional.of(sravani));
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

        StudentProfileUpdateRequest request = new StudentProfileUpdateRequest(
                "Sravani", "sravani@example.com", "  ", "", null, "   ", "", List.of("  ")
        );

        StudentResponse updated = studentProfileService.updateProfile(1L, request);

        assertNull(updated.title());
        assertNull(updated.targetRole());
        assertNull(updated.preferredLocation());
        assertNull(updated.availability());
        assertNull(updated.bio());
        assertTrue(updated.skills().isEmpty());
    }

    @Test
    void getProfile_whenMissing_throwsNotFound() {
        when(studentRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> studentProfileService.getProfile(99L));
    }
}
