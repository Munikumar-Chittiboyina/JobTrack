package com.jobtrack.backend.controller;

import com.jobtrack.backend.dto.ForgotPasswordRequest;
import com.jobtrack.backend.dto.LoginRequest;
import com.jobtrack.backend.dto.MessageResponse;
import com.jobtrack.backend.dto.RecruiterAuthResponse;
import com.jobtrack.backend.dto.RecruiterRegistrationRequest;
import com.jobtrack.backend.dto.RecruiterResponse;
import com.jobtrack.backend.dto.ResetPasswordRequest;
import com.jobtrack.backend.dto.ResetTokenValidationResponse;
import com.jobtrack.backend.entity.UserRole;
import com.jobtrack.backend.security.AuthenticatedRecruiter;
import com.jobtrack.backend.service.PasswordResetService;
import com.jobtrack.backend.service.RecruiterAuthService;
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
@RequestMapping("/api/recruiter/auth")
public class RecruiterAuthController {

    private final RecruiterAuthService recruiterAuthService;
    private final PasswordResetService passwordResetService;

    public RecruiterAuthController(
            RecruiterAuthService recruiterAuthService,
            PasswordResetService passwordResetService
    ) {
        this.recruiterAuthService = recruiterAuthService;
        this.passwordResetService = passwordResetService;
    }

    @PostMapping("/register")
    public ResponseEntity<RecruiterResponse> register(
            @Valid @RequestBody RecruiterRegistrationRequest request
    ) {
        RecruiterResponse created = recruiterAuthService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/login")
    public ResponseEntity<RecruiterAuthResponse> login(
            @Valid @RequestBody LoginRequest request
    ) {
        return ResponseEntity.ok(recruiterAuthService.login(request));
    }

    @GetMapping("/me")
    public ResponseEntity<RecruiterResponse> me(
            @AuthenticationPrincipal AuthenticatedRecruiter currentRecruiter
    ) {
        return ResponseEntity.ok(recruiterAuthService.getCurrentRecruiter(currentRecruiter.id()));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<MessageResponse> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request
    ) {
        return ResponseEntity.ok(
                passwordResetService.requestPasswordReset(request.email(), UserRole.RECRUITER)
        );
    }

    @GetMapping("/reset-password/validate")
    public ResponseEntity<ResetTokenValidationResponse> validateResetToken(
            @RequestParam String token
    ) {
        ResetTokenValidationResponse result =
                passwordResetService.validateResetToken(token, UserRole.RECRUITER);
        return result.valid()
                ? ResponseEntity.ok(result)
                : ResponseEntity.status(HttpStatus.BAD_REQUEST).body(result);
    }

    @PostMapping("/reset-password")
    public ResponseEntity<MessageResponse> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request
    ) {
        return ResponseEntity.ok(
                passwordResetService.resetPassword(request, UserRole.RECRUITER)
        );
    }
}
