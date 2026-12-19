package com.jobtrack.backend.service;

import com.jobtrack.backend.dto.AuthResponse;
import com.jobtrack.backend.dto.LoginRequest;
import com.jobtrack.backend.dto.RegistrationRequest;
import com.jobtrack.backend.dto.StudentResponse;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.exception.DuplicateEmailException;
import com.jobtrack.backend.exception.InvalidCredentialsException;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.repository.StudentRepository;
import com.jobtrack.backend.security.JwtService;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StudentAuthService {

    private final StudentRepository studentRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public StudentAuthService(
            StudentRepository studentRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.studentRepository = studentRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public StudentResponse register(RegistrationRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (studentRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateEmailException(
                    "A student account with email '" + normalizedEmail + "' already exists"
            );
        }

        Student student = new Student();
        student.setFullName(request.fullName().trim());
        student.setEmail(normalizedEmail);
        student.setPassword(passwordEncoder.encode(request.password()));

        Student saved = studentRepository.save(student);
        return StudentResponse.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        Student student = studentRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new InvalidCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), student.getPassword())) {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        String token = jwtService.generateToken(student);
        return AuthResponse.of(
                token,
                jwtService.getExpirationMs(),
                StudentResponse.fromEntity(student)
        );
    }

    @Transactional(readOnly = true)
    public StudentResponse getCurrentStudent(Long studentId) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student account not found"));
        return StudentResponse.fromEntity(student);
    }
}
