package com.jobtrack.backend.controller;

import com.jobtrack.backend.dto.AuthResponse;
import com.jobtrack.backend.dto.ForgotPasswordRequest;
import com.jobtrack.backend.dto.LoginRequest;
import com.jobtrack.backend.dto.MessageResponse;
import com.jobtrack.backend.dto.RegistrationRequest;
import com.jobtrack.backend.dto.ResetPasswordRequest;
import com.jobtrack.backend.dto.ResetTokenValidationResponse;
import com.jobtrack.backend.dto.StudentResponse;
import com.jobtrack.backend.entity.UserRole;
import com.jobtrack.backend.security.AuthenticatedStudent;
import com.jobtrack.backend.service.PasswordResetService;
import com.jobtrack.backend.service.StudentAuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final StudentAuthService studentAuthService;
    private final PasswordResetService passwordResetService;

    public AuthController(
            StudentAuthService studentAuthService,
            PasswordResetService passwordResetService
    ) {
        this.studentAuthService = studentAuthService;
        this.passwordResetService = passwordResetService;
    }

    @PostMapping("/register")
    public ResponseEntity<StudentResponse> register(
            @Valid @RequestBody RegistrationRequest request
    ) {
        StudentResponse created = studentAuthService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request
    ) {
        return ResponseEntity.ok(studentAuthService.login(request));
    }

    @GetMapping("/me")
    public ResponseEntity<StudentResponse> me(
            @AuthenticationPrincipal AuthenticatedStudent currentStudent
    ) {
        return ResponseEntity.ok(studentAuthService.getCurrentStudent(currentStudent.id()));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<MessageResponse> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request
    ) {
        return ResponseEntity.ok(
                passwordResetService.requestPasswordReset(request.email(), UserRole.STUDENT)
        );
    }

    @GetMapping("/reset-password/validate")
    public ResponseEntity<ResetTokenValidationResponse> validateResetToken(
            @RequestParam String token
    ) {
        ResetTokenValidationResponse result =
                passwordResetService.validateResetToken(token, UserRole.STUDENT);
        return result.valid()
                ? ResponseEntity.ok(result)
                : ResponseEntity.status(HttpStatus.BAD_REQUEST).body(result);
    }

    @PostMapping("/reset-password")
    public ResponseEntity<MessageResponse> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request
    ) {
        return ResponseEntity.ok(
                passwordResetService.resetPassword(request, UserRole.STUDENT)
        );
    }
}
