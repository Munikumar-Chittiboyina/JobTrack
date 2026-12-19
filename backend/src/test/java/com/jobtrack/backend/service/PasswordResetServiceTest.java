package com.jobtrack.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jobtrack.backend.dto.MessageResponse;
import com.jobtrack.backend.dto.ResetPasswordRequest;
import com.jobtrack.backend.dto.ResetTokenValidationResponse;
import com.jobtrack.backend.entity.PasswordResetToken;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.entity.UserRole;
import com.jobtrack.backend.repository.PasswordResetTokenRepository;
import com.jobtrack.backend.repository.RecruiterRepository;
import com.jobtrack.backend.repository.StudentRepository;
import java.time.LocalDateTime;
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
class PasswordResetServiceTest {

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private RecruiterRepository recruiterRepository;

    @Mock
    private PasswordResetTokenRepository tokenRepository;

    @Mock
    private PasswordResetNotificationService notificationService;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        service = new PasswordResetService(
                studentRepository,
                recruiterRepository,
                tokenRepository,
                notificationService,
                passwordEncoder,
                "http://localhost:5173",
                15,
                60
        );
    }

    private Student student(Long id, String email, String rawPassword) {
        Student s = new Student();
        s.setId(id);
        s.setFullName("Aarav Sharma");
        s.setEmail(email);
        s.setPassword(passwordEncoder.encode(rawPassword));
        return s;
    }

    private Recruiter recruiter(Long id, String email, String rawPassword) {
        Recruiter r = new Recruiter();
        r.setId(id);
        r.setFullName("Priya Nair");
        r.setEmail(email);
        r.setPassword(passwordEncoder.encode(rawPassword));
        return r;
    }

    @Test
    void requestPasswordReset_forStudent_storesOnlyHashedTokenAndSendsEmail() {
        Student s = student(10L, "aarav@example.com", "OldPassword1");
        when(studentRepository.findByEmailIgnoreCase("aarav@example.com"))
                .thenReturn(Optional.of(s));
        when(tokenRepository.findTopByAccountTypeAndAccountIdOrderByCreatedAtDesc(UserRole.STUDENT, 10L))
                .thenReturn(Optional.empty());

        MessageResponse response = service.requestPasswordReset("  Aarav@Example.com ", UserRole.STUDENT);

        assertThat(response.message()).isEqualTo(PasswordResetService.GENERIC_REQUEST_MESSAGE);

        ArgumentCaptor<PasswordResetToken> tokenCaptor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).invalidateActiveTokensForAccount(eq(UserRole.STUDENT), eq(10L), any());
        verify(tokenRepository).save(tokenCaptor.capture());

        PasswordResetToken savedToken = tokenCaptor.getValue();
        assertThat(savedToken.getAccountType()).isEqualTo(UserRole.STUDENT);
        assertThat(savedToken.getAccountId()).isEqualTo(10L);
        assertThat(savedToken.isUsed()).isFalse();
        assertThat(savedToken.getTokenHash()).hasSize(64);
        assertThat(savedToken.getExpiresAt()).isAfter(LocalDateTime.now().plusMinutes(14));

        ArgumentCaptor<String> linkCaptor = ArgumentCaptor.forClass(String.class);
        verify(notificationService).sendPasswordResetEmail(
                eq("aarav@example.com"),
                eq("Aarav Sharma"),
                eq(UserRole.STUDENT),
                linkCaptor.capture(),
                eq(15)
        );
        String sentLink = linkCaptor.getValue();
        assertThat(sentLink).startsWith("http://localhost:5173/?resetToken=");
        assertThat(sentLink).endsWith("&portal=student");
        // Ensure raw token in email is NOT equal to stored SHA-256 hash
        String rawToken = sentLink.substring(sentLink.indexOf("resetToken=") + 11, sentLink.indexOf("&portal="));
        assertThat(savedToken.getTokenHash()).isNotEqualTo(rawToken);
        assertThat(savedToken.getTokenHash()).isEqualTo(PasswordResetService.hashToken(rawToken));
    }

    @Test
    void requestPasswordReset_forRecruiter_bindsToRecruiterPortal() {
        Recruiter r = recruiter(20L, "priya@stripe.com", "OldRecruitPass1");
        when(recruiterRepository.findByEmailIgnoreCase("priya@stripe.com"))
                .thenReturn(Optional.of(r));
        when(tokenRepository.findTopByAccountTypeAndAccountIdOrderByCreatedAtDesc(UserRole.RECRUITER, 20L))
                .thenReturn(Optional.empty());

        MessageResponse response = service.requestPasswordReset("priya@stripe.com", UserRole.RECRUITER);

        assertThat(response.message()).isEqualTo(PasswordResetService.GENERIC_REQUEST_MESSAGE);

        ArgumentCaptor<String> linkCaptor = ArgumentCaptor.forClass(String.class);
        verify(notificationService).sendPasswordResetEmail(
                eq("priya@stripe.com"),
                eq("Priya Nair"),
                eq(UserRole.RECRUITER),
                linkCaptor.capture(),
                eq(15)
        );
        assertThat(linkCaptor.getValue()).endsWith("&portal=recruiter");
    }

    @Test
    void requestPasswordReset_normalizesLanBaseUrlWithoutHardcodingLocalhost() {
        PasswordResetService lanService = new PasswordResetService(
                studentRepository,
                recruiterRepository,
                tokenRepository,
                notificationService,
                passwordEncoder,
                "http://192.168.1.25:5173///",
                15,
                60
        );
        Student s = student(10L, "aarav@example.com", "OldPassword1");
        when(studentRepository.findByEmailIgnoreCase("aarav@example.com")).thenReturn(Optional.of(s));
        when(tokenRepository.findTopByAccountTypeAndAccountIdOrderByCreatedAtDesc(UserRole.STUDENT, 10L))
                .thenReturn(Optional.empty());

        lanService.requestPasswordReset("aarav@example.com", UserRole.STUDENT);

        ArgumentCaptor<String> linkCaptor = ArgumentCaptor.forClass(String.class);
        verify(notificationService).sendPasswordResetEmail(
                eq("aarav@example.com"),
                eq("Aarav Sharma"),
                eq(UserRole.STUDENT),
                linkCaptor.capture(),
                eq(15)
        );
        assertThat(linkCaptor.getValue())
                .startsWith("http://192.168.1.25:5173/?resetToken=")
                .endsWith("&portal=student")
                .doesNotContain("localhost");
    }

    @Test
    void requestPasswordReset_withInvalidBaseUrl_throwsIllegalStateException() {
        PasswordResetService misconfiguredService = new PasswordResetService(
                studentRepository,
                recruiterRepository,
                tokenRepository,
                notificationService,
                passwordEncoder,
                "localhost:5173",
                15,
                60
        );
        Student s = student(10L, "aarav@example.com", "OldPassword1");
        when(studentRepository.findByEmailIgnoreCase("aarav@example.com")).thenReturn(Optional.of(s));
        when(tokenRepository.findTopByAccountTypeAndAccountIdOrderByCreatedAtDesc(UserRole.STUDENT, 10L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> misconfiguredService.requestPasswordReset("aarav@example.com", UserRole.STUDENT))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FRONTEND_BASE_URL");
    }

    @Test
    void requestPasswordReset_forUnknownEmail_returnsSameGenericMessageAndSendsNothing() {
        when(studentRepository.findByEmailIgnoreCase("ghost@example.com"))
                .thenReturn(Optional.empty());

        MessageResponse response = service.requestPasswordReset("ghost@example.com", UserRole.STUDENT);

        assertThat(response.message()).isEqualTo(PasswordResetService.GENERIC_REQUEST_MESSAGE);
        verify(tokenRepository, never()).save(any());
        verify(notificationService, never()).sendPasswordResetEmail(any(), any(), any(), any(), anyInt());
    }

    @Test
    void requestPasswordReset_withinCooldownWindow_silentlySkipsNewToken() {
        Student s = student(10L, "aarav@example.com", "OldPassword1");
        PasswordResetToken recent = new PasswordResetToken();
        recent.setCreatedAt(LocalDateTime.now().minusSeconds(20));

        when(studentRepository.findByEmailIgnoreCase("aarav@example.com")).thenReturn(Optional.of(s));
        when(tokenRepository.findTopByAccountTypeAndAccountIdOrderByCreatedAtDesc(UserRole.STUDENT, 10L))
                .thenReturn(Optional.of(recent));

        MessageResponse response = service.requestPasswordReset("aarav@example.com", UserRole.STUDENT);

        assertThat(response.message()).isEqualTo(PasswordResetService.GENERIC_REQUEST_MESSAGE);
        verify(tokenRepository, never()).save(any());
        verify(notificationService, never()).sendPasswordResetEmail(any(), any(), any(), any(), anyInt());
    }

    @Test
    void requestPasswordReset_whenEmailThrows_doesNotFailRequest() {
        Student s = student(10L, "aarav@example.com", "OldPassword1");
        when(studentRepository.findByEmailIgnoreCase("aarav@example.com")).thenReturn(Optional.of(s));
        when(tokenRepository.findTopByAccountTypeAndAccountIdOrderByCreatedAtDesc(UserRole.STUDENT, 10L))
                .thenReturn(Optional.empty());
        doThrow(new RuntimeException("SMTP unavailable"))
                .when(notificationService).sendPasswordResetEmail(any(), any(), any(), any(), anyInt());

        MessageResponse response = service.requestPasswordReset("aarav@example.com", UserRole.STUDENT);
        assertThat(response.message()).isEqualTo(PasswordResetService.GENERIC_REQUEST_MESSAGE);
    }

    @Test
    void resetPassword_withValidStudentToken_updatesBCryptHashAndInvalidatesToken() {
        String rawToken = PasswordResetService.generateSecureToken();
        String tokenHash = PasswordResetService.hashToken(rawToken);
        Student s = student(10L, "aarav@example.com", "OldPassword1");

        PasswordResetToken stored = new PasswordResetToken();
        stored.setId(1L);
        stored.setAccountType(UserRole.STUDENT);
        stored.setAccountId(10L);
        stored.setTokenHash(tokenHash);
        stored.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        stored.setUsed(false);

        when(tokenRepository.findByTokenHashAndAccountType(tokenHash, UserRole.STUDENT))
                .thenReturn(Optional.of(stored));
        when(studentRepository.findById(10L)).thenReturn(Optional.of(s));

        MessageResponse response = service.resetPassword(
                new ResetPasswordRequest(rawToken, "NewStrongPass2!", "NewStrongPass2!"),
                UserRole.STUDENT
        );

        assertThat(response.message()).isEqualTo(PasswordResetService.RESET_SUCCESS_MESSAGE);
        assertThat(passwordEncoder.matches("OldPassword1", s.getPassword())).isFalse();
        assertThat(passwordEncoder.matches("NewStrongPass2!", s.getPassword())).isTrue();
        assertThat(stored.isUsed()).isTrue();
        assertThat(stored.getUsedAt()).isNotNull();
        verify(studentRepository).save(s);
        verify(tokenRepository).save(stored);
        verify(tokenRepository).invalidateActiveTokensForAccount(eq(UserRole.STUDENT), eq(10L), any());
    }

    @Test
    void resetPassword_withValidRecruiterToken_updatesRecruiterPassword() {
        String rawToken = PasswordResetService.generateSecureToken();
        String tokenHash = PasswordResetService.hashToken(rawToken);
        Recruiter r = recruiter(20L, "priya@stripe.com", "OldRecruit1");

        PasswordResetToken stored = new PasswordResetToken();
        stored.setAccountType(UserRole.RECRUITER);
        stored.setAccountId(20L);
        stored.setTokenHash(tokenHash);
        stored.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        stored.setUsed(false);

        when(tokenRepository.findByTokenHashAndAccountType(tokenHash, UserRole.RECRUITER))
                .thenReturn(Optional.of(stored));
        when(recruiterRepository.findById(20L)).thenReturn(Optional.of(r));

        service.resetPassword(
                new ResetPasswordRequest(rawToken, "NewRecruit2!", "NewRecruit2!"),
                UserRole.RECRUITER
        );

        assertThat(passwordEncoder.matches("OldRecruit1", r.getPassword())).isFalse();
        assertThat(passwordEncoder.matches("NewRecruit2!", r.getPassword())).isTrue();
        assertThat(stored.isUsed()).isTrue();
    }

    @Test
    void validateAndReset_rejectInvalidExpiredReusedAndWrongAccountTypeTokens() {
        String rawToken = PasswordResetService.generateSecureToken();
        String tokenHash = PasswordResetService.hashToken(rawToken);

        // Invalid token
        when(tokenRepository.findByTokenHashAndAccountType(tokenHash, UserRole.STUDENT))
                .thenReturn(Optional.empty());
        assertThat(service.validateResetToken(rawToken, UserRole.STUDENT).valid()).isFalse();
        assertThatThrownBy(() -> service.resetPassword(
                new ResetPasswordRequest(rawToken, "NewPass123!", "NewPass123!"),
                UserRole.STUDENT
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessage(PasswordResetService.INVALID_TOKEN_MESSAGE);

        // Expired token
        PasswordResetToken expired = new PasswordResetToken();
        expired.setAccountType(UserRole.STUDENT);
        expired.setAccountId(10L);
        expired.setTokenHash(tokenHash);
        expired.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        expired.setUsed(false);
        when(tokenRepository.findByTokenHashAndAccountType(tokenHash, UserRole.STUDENT))
                .thenReturn(Optional.of(expired));
        assertThat(service.validateResetToken(rawToken, UserRole.STUDENT).valid()).isFalse();

        // Already used token
        PasswordResetToken used = new PasswordResetToken();
        used.setAccountType(UserRole.STUDENT);
        used.setAccountId(10L);
        used.setTokenHash(tokenHash);
        used.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        used.setUsed(true);
        when(tokenRepository.findByTokenHashAndAccountType(tokenHash, UserRole.STUDENT))
                .thenReturn(Optional.of(used));
        assertThatThrownBy(() -> service.resetPassword(
                new ResetPasswordRequest(rawToken, "NewPass123!", "NewPass123!"),
                UserRole.STUDENT
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessage(PasswordResetService.INVALID_TOKEN_MESSAGE);

        // Cross-account type: Student token rejected on Recruiter endpoint
        when(tokenRepository.findByTokenHashAndAccountType(tokenHash, UserRole.RECRUITER))
                .thenReturn(Optional.empty());
        ResetTokenValidationResponse wrongPortal = service.validateResetToken(rawToken, UserRole.RECRUITER);
        assertThat(wrongPortal.valid()).isFalse();
    }

    @Test
    void resetPassword_withMismatchedPasswords_throwsIllegalArgument() {
        assertThatThrownBy(() -> service.resetPassword(
                new ResetPasswordRequest("some-token", "PasswordOne1", "PasswordTwo2"),
                UserRole.STUDENT
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Passwords do not match");
        verify(tokenRepository, never()).findByTokenHashAndAccountType(any(), any());
    }
}
