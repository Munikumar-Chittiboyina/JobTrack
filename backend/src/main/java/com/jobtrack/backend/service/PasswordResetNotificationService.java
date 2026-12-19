package com.jobtrack.backend.service;

import com.jobtrack.backend.entity.UserRole;
import com.jobtrack.backend.service.PasswordResetEmailTemplateBuilder.ResetEmailContent;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class PasswordResetNotificationService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetNotificationService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final PasswordResetEmailTemplateBuilder templateBuilder;
    private final boolean mailEnabled;
    private final String mailFrom;
    private final String mailHost;
    private final String mailUsername;

    public PasswordResetNotificationService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            PasswordResetEmailTemplateBuilder templateBuilder,
            @Value("${app.mail.enabled:false}") boolean mailEnabled,
            @Value("${app.mail.from:}") String mailFrom,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${spring.mail.username:}") String mailUsername
    ) {
        this.mailSenderProvider = mailSenderProvider;
        this.templateBuilder = templateBuilder;
        this.mailEnabled = mailEnabled;
        this.mailFrom = normalizeBlank(mailFrom);
        this.mailHost = normalizeBlank(mailHost);
        this.mailUsername = normalizeBlank(mailUsername);
    }

    public void sendPasswordResetEmail(
            String recipientEmail,
            String recipientName,
            UserRole accountType,
            String resetLink,
            int expirationMinutes
    ) {
        String normalizedRecipient = normalizeBlank(recipientEmail);
        if (!mailEnabled) {
            log.warn("Email notifications disabled; skipping password reset email for accountType={}",
                    accountType);
            return;
        }
        if (mailHost == null) {
            log.warn("MAIL_HOST is not configured; skipping password reset email for accountType={}",
                    accountType);
            return;
        }
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            log.warn("JavaMailSender bean is unavailable; skipping password reset email for accountType={}",
                    accountType);
            return;
        }
        if (normalizedRecipient == null) {
            log.warn("Recipient email missing; skipping password reset email for accountType={}",
                    accountType);
            return;
        }
        String senderAddress = mailFrom != null ? mailFrom : mailUsername;
        if (senderAddress == null) {
            log.warn("MAIL_FROM/MAIL_USERNAME is not configured; skipping password reset email for accountType={}",
                    accountType);
            return;
        }

        ResetEmailContent content = templateBuilder.buildResetEmail(
                recipientName,
                accountType,
                resetLink,
                expirationMinutes
        );

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    mimeMessage,
                    true,
                    StandardCharsets.UTF_8.name()
            );
            helper.setFrom(senderAddress);
            helper.setTo(normalizedRecipient);
            helper.setSubject(content.subject());
            helper.setText(content.plainTextBody(), content.htmlBody());

            mailSender.send(mimeMessage);
            // Never log raw tokens, reset links, recipient emails, or SMTP credentials.
            log.info("Sent password reset email for accountType={}", accountType);
        } catch (Exception ex) {
            Throwable cause = ex.getCause();
            String causeName = cause != null ? cause.getClass().getSimpleName() : "none";
            log.warn("Failed to send password reset email for accountType={} (reason={}, cause={})",
                    accountType, ex.getClass().getSimpleName(), causeName);
        }
    }

    private String normalizeBlank(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
