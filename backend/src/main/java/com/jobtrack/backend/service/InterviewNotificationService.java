package com.jobtrack.backend.service;

import com.jobtrack.backend.entity.Interview;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.service.InterviewEmailTemplateBuilder.EmailContent;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class InterviewNotificationService {

    private static final Logger log = LoggerFactory.getLogger(InterviewNotificationService.class);
    private static final int MAX_ERROR_LENGTH = 240;
    private static final int MAX_CAUSE_DEPTH = 10;
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern CREDENTIAL_KV_PATTERN = Pattern.compile(
            "(?i)\\b(password|passwd|pwd|pass|secret|token|apikey|api_key|credential|username|user)\\s*[:=]\\s*[^\\s,;]+"
    );
    private static final Pattern AUTH_TOKEN_PATTERN = Pattern.compile(
            "(?i)\\b(bearer|basic|auth\\s+(?:plain|login))\\s+[A-Za-z0-9+/=._-]+"
    );
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("[\\r\\n\\t\\s]+");

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final InterviewEmailTemplateBuilder templateBuilder;
    private final boolean mailEnabled;
    private final String mailFrom;
    private final String mailHost;
    private final String mailUsername;

    public InterviewNotificationService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            InterviewEmailTemplateBuilder templateBuilder,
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

    public void sendInterviewScheduled(Interview interview) {
        sendSafely("SCHEDULED", interview, templateBuilder.buildScheduledEmail(interview));
    }

    public void sendInterviewRescheduled(Interview interview) {
        sendSafely("RESCHEDULED", interview, templateBuilder.buildRescheduledEmail(interview));
    }

    public void sendInterviewCancelled(Interview interview) {
        sendSafely("CANCELLED", interview, templateBuilder.buildCancelledEmail(interview));
    }

    private void sendSafely(String eventType, Interview interview, EmailContent content) {
        Long interviewId = interview != null ? interview.getId() : null;

        if (!mailEnabled) {
            log.debug("Email notifications disabled; skipping {} email for interviewId={}",
                    eventType, interviewId);
            return;
        }

        if (mailHost == null) {
            log.warn("MAIL_HOST is not configured; skipping {} email for interviewId={}",
                    eventType, interviewId);
            return;
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            log.warn("JavaMailSender bean is unavailable; skipping {} email for interviewId={}",
                    eventType, interviewId);
            return;
        }

        Student student = interview != null ? interview.getStudent() : null;
        String recipientEmail = student != null ? normalizeBlank(student.getEmail()) : null;
        if (recipientEmail == null) {
            log.warn("Student email is missing; skipping {} email for interviewId={}",
                    eventType, interviewId);
            return;
        }

        String senderAddress = mailFrom != null ? mailFrom : mailUsername;
        if (senderAddress == null) {
            log.warn("MAIL_FROM/MAIL_USERNAME is not configured; skipping {} email for interviewId={}",
                    eventType, interviewId);
            return;
        }

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    mimeMessage,
                    true,
                    StandardCharsets.UTF_8.name()
            );
            helper.setFrom(senderAddress);
            helper.setTo(recipientEmail);
            helper.setSubject(content.subject());
            helper.setText(content.plainTextBody(), content.htmlBody());

            mailSender.send(mimeMessage);
            log.info("Sent {} interview email notification for interviewId={}",
                    eventType, interviewId);
        } catch (Exception ex) {
            // Log safely and concisely without exposing SMTP server error messages,
            // credentials, message content, or stack traces.
            Throwable rootCause = findRootCause(ex);
            String reason = ex.getClass().getSimpleName();
            String causeClass = rootCause != ex ? rootCause.getClass().getSimpleName() : "none";
            log.warn(
                    "Failed to send {} interview email notification for interviewId={} "
                            + "(reason={}, cause={})",
                    eventType,
                    interviewId,
                    reason,
                    causeClass
            );
        }
    }

    Throwable findRootCause(Throwable throwable) {
        Throwable current = throwable;
        for (int depth = 0; depth < MAX_CAUSE_DEPTH; depth++) {
            Throwable next = current.getCause();
            if (next == null || next == current) {
                break;
            }
            current = next;
        }
        return current;
    }

    String sanitizeErrorMessage(String rawMessage) {
        String normalized = normalizeBlank(rawMessage);
        if (normalized == null) {
            return "none";
        }
        String sanitized = WHITESPACE_PATTERN.matcher(normalized).replaceAll(" ");
        sanitized = redactExact(sanitized, mailUsername, "[redacted-user]");
        sanitized = redactExact(sanitized, mailFrom, "[redacted-email]");
        sanitized = EMAIL_PATTERN.matcher(sanitized).replaceAll("[redacted-email]");
        sanitized = AUTH_TOKEN_PATTERN.matcher(sanitized).replaceAll("$1 [redacted]");
        sanitized = CREDENTIAL_KV_PATTERN.matcher(sanitized).replaceAll("$1=[redacted]");
        if (sanitized.length() > MAX_ERROR_LENGTH) {
            return sanitized.substring(0, MAX_ERROR_LENGTH) + "...";
        }
        return sanitized;
    }

    private String redactExact(String text, String sensitiveValue, String replacement) {
        if (sensitiveValue == null || sensitiveValue.isEmpty()) {
            return text;
        }
        return Pattern.compile(Pattern.quote(sensitiveValue), Pattern.CASE_INSENSITIVE)
                .matcher(text)
                .replaceAll(replacement);
    }

    private String normalizeBlank(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
