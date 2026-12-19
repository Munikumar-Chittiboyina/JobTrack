package com.jobtrack.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jobtrack.backend.dto.AuthResponse;
import com.jobtrack.backend.dto.LoginRequest;
import com.jobtrack.backend.dto.RegistrationRequest;
import com.jobtrack.backend.dto.StudentResponse;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.exception.DuplicateEmailException;
import com.jobtrack.backend.exception.InvalidCredentialsException;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.repository.StudentRepository;
import com.jobtrack.backend.security.AuthenticatedStudent;
import com.jobtrack.backend.security.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class StudentAuthServiceTest {

    @Mock
    private StudentRepository studentRepository;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private StudentAuthService studentAuthService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        jwtService = new JwtService(
                new ObjectMapper(),
                "unit-test-jwt-secret-key-at-least-32-bytes-long",
                60_000L
        );
        studentAuthService = new StudentAuthService(studentRepository, passwordEncoder, jwtService);
    }

    @Test
    void register_savesStudentWithBCryptHashAndNormalizesFields() {
        RegistrationRequest request = new RegistrationRequest(
                "  Aarav Sharma  ",
                "  Aarav.Sharma@Example.COM ",
                "SecurePass99"
        );
        when(studentRepository.existsByEmailIgnoreCase("aarav.sharma@example.com"))
                .thenReturn(false);
        when(studentRepository.save(any(Student.class))).thenAnswer(invocation -> {
            Student student = invocation.getArgument(0);
            student.setId(7L);
            return student;
        });

        StudentResponse response = studentAuthService.register(request);

        ArgumentCaptor<Student> captor = ArgumentCaptor.forClass(Student.class);
        verify(studentRepository).save(captor.capture());
        Student savedEntity = captor.getValue();

        assertThat(savedEntity.getFullName()).isEqualTo("Aarav Sharma");
        assertThat(savedEntity.getEmail()).isEqualTo("aarav.sharma@example.com");
        assertThat(savedEntity.getPassword()).startsWith("$2");
        assertThat(passwordEncoder.matches("SecurePass99", savedEntity.getPassword())).isTrue();
        assertThat(response.id()).isEqualTo(7L);
    }

    @Test
    void register_whenEmailExists_throwsDuplicateEmailException() {
        RegistrationRequest request = new RegistrationRequest(
                "Aarav Sharma",
                "aarav@example.com",
                "SecurePass99"
        );
        when(studentRepository.existsByEmailIgnoreCase("aarav@example.com")).thenReturn(true);

        assertThatThrownBy(() -> studentAuthService.register(request))
                .isInstanceOf(DuplicateEmailException.class);
        verify(studentRepository, never()).save(any(Student.class));
    }

    @Test
    void login_withValidCredentials_returnsValidJwtAndSafeStudentResponse() {
        Student student = new Student();
        student.setId(7L);
        student.setFullName("Aarav Sharma");
        student.setEmail("aarav@example.com");
        student.setPassword(passwordEncoder.encode("SecurePass99"));

        when(studentRepository.findByEmailIgnoreCase("aarav@example.com"))
                .thenReturn(Optional.of(student));

        AuthResponse authResponse = studentAuthService.login(
                new LoginRequest("  Aarav@Example.COM ", "SecurePass99")
        );

        assertThat(authResponse.tokenType()).isEqualTo("Bearer");
        assertThat(authResponse.expiresIn()).isEqualTo(60_000L);
        assertThat(authResponse.student().id()).isEqualTo(7L);
        assertThat(authResponse.student().email()).isEqualTo("aarav@example.com");

        Optional<AuthenticatedStudent> parsed = jwtService.parseAndValidateToken(authResponse.token());
        assertThat(parsed).contains(new AuthenticatedStudent(7L, "aarav@example.com"));
    }

    @Test
    void login_withUnknownEmail_throwsInvalidCredentials() {
        when(studentRepository.findByEmailIgnoreCase("missing@example.com"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> studentAuthService.login(
                new LoginRequest("missing@example.com", "SecurePass99")
        )).isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void login_withWrongPassword_throwsInvalidCredentials() {
        Student student = new Student();
        student.setId(7L);
        student.setEmail("aarav@example.com");
        student.setPassword(passwordEncoder.encode("CorrectPass99"));

        when(studentRepository.findByEmailIgnoreCase("aarav@example.com"))
                .thenReturn(Optional.of(student));

        assertThatThrownBy(() -> studentAuthService.login(
                new LoginRequest("aarav@example.com", "WrongPass99")
        )).isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void getCurrentStudent_whenMissing_throwsNotFound() {
        when(studentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> studentAuthService.getCurrentStudent(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
