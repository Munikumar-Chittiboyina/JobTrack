package com.jobtrack.backend.service;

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
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasswordResetService {

    public static final String GENERIC_REQUEST_MESSAGE =
            "If an account with that email exists, a password reset link has been sent.";
    public static final String INVALID_TOKEN_MESSAGE =
            "This password reset link is invalid or has expired.";
    public static final String VALID_TOKEN_MESSAGE =
            "Reset link verified. Please enter your new password.";
    public static final String RESET_SUCCESS_MESSAGE =
            "Your password has been reset successfully. Please sign in with your new password.";

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final int TOKEN_BYTE_LENGTH = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final StudentRepository studentRepository;
    private final RecruiterRepository recruiterRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordResetNotificationService notificationService;
    private final PasswordEncoder passwordEncoder;
    private final String resetBaseUrl;
    private final int expirationMinutes;
    private final long cooldownSeconds;

    public PasswordResetService(
            StudentRepository studentRepository,
            RecruiterRepository recruiterRepository,
            PasswordResetTokenRepository tokenRepository,
            PasswordResetNotificationService notificationService,
            PasswordEncoder passwordEncoder,
            @Value("${app.password-reset.base-url:}") String resetBaseUrl,
            @Value("${app.password-reset.expiration-minutes:15}") int expirationMinutes,
            @Value("${app.password-reset.cooldown-seconds:60}") long cooldownSeconds
    ) {
        this.studentRepository = studentRepository;
        this.recruiterRepository = recruiterRepository;
        this.tokenRepository = tokenRepository;
        this.notificationService = notificationService;
        this.passwordEncoder = passwordEncoder;
        this.resetBaseUrl = stripTrailingSlash(resetBaseUrl);
        this.expirationMinutes = Math.max(expirationMinutes, 1);
        this.cooldownSeconds = Math.max(cooldownSeconds, 0L);
    }

    @Transactional
    public MessageResponse requestPasswordReset(String rawEmail, UserRole accountType) {
        String email = normalizeEmail(rawEmail);
        if (email.isEmpty()) {
            return new MessageResponse(GENERIC_REQUEST_MESSAGE);
        }

        if (accountType == UserRole.STUDENT) {
            studentRepository.findByEmailIgnoreCase(email).ifPresent(student ->
                    issueAndSendToken(student.getId(), student.getEmail(), student.getFullName(), UserRole.STUDENT)
            );
        } else if (accountType == UserRole.RECRUITER) {
            recruiterRepository.findByEmailIgnoreCase(email).ifPresent(recruiter ->
                    issueAndSendToken(recruiter.getId(), recruiter.getEmail(), recruiter.getFullName(), UserRole.RECRUITER)
            );
        }

        // Always return an identical message to prevent account enumeration.
        return new MessageResponse(GENERIC_REQUEST_MESSAGE);
    }

    @Transactional(readOnly = true)
    public ResetTokenValidationResponse validateResetToken(String rawToken, UserRole expectedAccountType) {
        Optional<PasswordResetToken> activeToken =
                findValidToken(rawToken, expectedAccountType, LocalDateTime.now());
        if (activeToken.isEmpty()) {
            return new ResetTokenValidationResponse(false, INVALID_TOKEN_MESSAGE);
        }
        return new ResetTokenValidationResponse(true, VALID_TOKEN_MESSAGE);
    }

    @Transactional
    public MessageResponse resetPassword(ResetPasswordRequest request, UserRole expectedAccountType) {
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new IllegalArgumentException("Passwords do not match");
        }

        LocalDateTime now = LocalDateTime.now();
        PasswordResetToken resetToken = findValidToken(request.token(), expectedAccountType, now)
                .orElseThrow(() -> new IllegalArgumentException(INVALID_TOKEN_MESSAGE));

        String encodedPassword = passwordEncoder.encode(request.newPassword());

        if (expectedAccountType == UserRole.STUDENT) {
            Student student = studentRepository.findById(resetToken.getAccountId())
                    .orElseThrow(() -> new IllegalArgumentException(INVALID_TOKEN_MESSAGE));
            student.setPassword(encodedPassword);
            studentRepository.save(student);
        } else if (expectedAccountType == UserRole.RECRUITER) {
            Recruiter recruiter = recruiterRepository.findById(resetToken.getAccountId())
                    .orElseThrow(() -> new IllegalArgumentException(INVALID_TOKEN_MESSAGE));
            recruiter.setPassword(encodedPassword);
            recruiterRepository.save(recruiter);
        } else {
            throw new IllegalArgumentException(INVALID_TOKEN_MESSAGE);
        }

        // Mark this token used and invalidate any other active reset tokens for the same account.
        resetToken.setUsed(true);
        resetToken.setUsedAt(now);
        tokenRepository.save(resetToken);
        tokenRepository.invalidateActiveTokensForAccount(
                expectedAccountType,
                resetToken.getAccountId(),
                now
        );

        log.info("Password reset completed for accountType={}", expectedAccountType);
        return new MessageResponse(RESET_SUCCESS_MESSAGE);
    }

    private void issueAndSendToken(
            Long accountId,
            String recipientEmail,
            String recipientName,
            UserRole accountType
    ) {
        LocalDateTime now = LocalDateTime.now();

        if (cooldownSeconds > 0) {
            Optional<PasswordResetToken> latest =
                    tokenRepository.findTopByAccountTypeAndAccountIdOrderByCreatedAtDesc(accountType, accountId);
            if (latest.isPresent()
                    && latest.get().getCreatedAt() != null
                    && latest.get().getCreatedAt().plusSeconds(cooldownSeconds).isAfter(now)) {
                log.debug("Password reset request within cooldown window; skipping for accountType={}",
                        accountType);
                return;
            }
        }

        // Invalidate any previous unused tokens before issuing a new one.
        tokenRepository.invalidateActiveTokensForAccount(accountType, accountId, now);

        String rawToken = generateSecureToken();
        String tokenHash = hashToken(rawToken);

        PasswordResetToken entity = new PasswordResetToken();
        entity.setAccountType(accountType);
        entity.setAccountId(accountId);
        entity.setTokenHash(tokenHash);
        entity.setExpiresAt(now.plusMinutes(expirationMinutes));
        entity.setUsed(false);
        entity.setCreatedAt(now);
        tokenRepository.save(entity);

        String resetLink = buildResetLink(rawToken, accountType);
        sendEmailSafely(recipientEmail, recipientName, accountType, resetLink);
    }

    private void sendEmailSafely(
            String recipientEmail,
            String recipientName,
            UserRole accountType,
            String resetLink
    ) {
        try {
            notificationService.sendPasswordResetEmail(
                    recipientEmail,
                    recipientName,
                    accountType,
                    resetLink,
                    expirationMinutes
            );
        } catch (Exception ex) {
            // Never log tokens, links, emails, or credentials; never expose mail outages.
            log.warn("Unexpected error while dispatching password reset email for accountType={} (reason={})",
                    accountType, ex.getClass().getSimpleName());
        }
    }

    private Optional<PasswordResetToken> findValidToken(
            String rawToken,
            UserRole expectedAccountType,
            LocalDateTime now
    ) {
        if (rawToken == null || rawToken.isBlank() || expectedAccountType == null) {
            return Optional.empty();
        }
        String tokenHash = hashToken(rawToken.trim());
        return tokenRepository.findByTokenHashAndAccountType(tokenHash, expectedAccountType)
                .filter(token -> !token.isUsed())
                .filter(token -> token.getExpiresAt() != null && token.getExpiresAt().isAfter(now));
    }

    private String buildResetLink(String rawToken, UserRole accountType) {
        if (!isValidBaseUrl(resetBaseUrl)) {
            throw new IllegalStateException(
                    "FRONTEND_BASE_URL (app.password-reset.base-url) must be a valid http:// or https:// URL"
            );
        }
        String portal = accountType == UserRole.RECRUITER ? "recruiter" : "student";
        String encodedToken = URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
        return resetBaseUrl + "/?resetToken=" + encodedToken + "&portal=" + portal;
    }

    private boolean isValidBaseUrl(String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            return scheme != null
                    && (scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
                    && host != null
                    && !host.isBlank();
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    static String generateSecureToken() {
        byte[] bytes = new byte[TOKEN_BYTE_LENGTH];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    private String normalizeEmail(String value) {
        if (value == null) {
            return "";
        }
        return value.trim().toLowerCase();
    }

    private String stripTrailingSlash(String url) {
        if (url == null || url.isBlank()) {
            return "";
        }
        return url.trim().replaceAll("/+$", "");
    }
}
