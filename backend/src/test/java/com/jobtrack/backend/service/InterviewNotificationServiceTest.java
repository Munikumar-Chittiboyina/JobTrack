package com.jobtrack.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jobtrack.backend.entity.Interview;
import com.jobtrack.backend.entity.InterviewMode;
import com.jobtrack.backend.entity.InterviewRound;
import com.jobtrack.backend.entity.InterviewStatus;
import com.jobtrack.backend.entity.Student;
import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.BodyPart;
import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

@ExtendWith(OutputCaptureExtension.class)
class InterviewNotificationServiceTest {

    private final InterviewEmailTemplateBuilder templateBuilder = new InterviewEmailTemplateBuilder();

    private Interview sampleInterview() {
        Student student = new Student();
        student.setId(10L);
        student.setFullName("Aarav Sharma");
        student.setEmail("aarav@example.com");

        Interview interview = new Interview();
        interview.setId(55L);
        interview.setStudent(student);
        interview.setJobTitle("Backend Engineer");
        interview.setCompanyName("Stripe");
        interview.setInterviewRound(InterviewRound.TECHNICAL);
        interview.setInterviewDate(LocalDate.of(2026, 6, 1));
        interview.setInterviewTime(LocalTime.of(11, 0));
        interview.setInterviewMode(InterviewMode.ONLINE);
        interview.setMeetingLink("https://meet.example.com/room-55");
        interview.setInstructions("Please join 5 minutes early.");
        interview.setStatus(InterviewStatus.SCHEDULED);
        return interview;
    }

    @SuppressWarnings("unchecked")
    private ObjectProvider<JavaMailSender> providerReturning(JavaMailSender sender) {
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(sender);
        return provider;
    }

    private MimeMessage newEmptyMimeMessage() {
        return new MimeMessage(Session.getInstance(new Properties()));
    }

    @Test
    void sendInterviewScheduled_sendsMultipartHtmlAndPlainTextEmail() throws Exception {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        when(mailSender.createMimeMessage()).thenReturn(newEmptyMimeMessage());

        InterviewNotificationService service = new InterviewNotificationService(
                providerReturning(mailSender),
                templateBuilder,
                true,
                "noreply@jobtrack.example.com",
                "smtp.example.com",
                "smtp-user"
        );

        service.sendInterviewScheduled(sampleInterview());

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());

        MimeMessage sent = captor.getValue();
        assertThat(sent.getSubject()).isEqualTo("Interview Scheduled: Backend Engineer at Stripe");
        assertThat(sent.getAllRecipients()[0].toString()).isEqualTo("aarav@example.com");
        assertThat(sent.getFrom()[0].toString()).isEqualTo("noreply@jobtrack.example.com");

        sent.saveChanges();
        String plain = findBodyByContentType(sent.getContent(), "text/plain");
        String html = findBodyByContentType(sent.getContent(), "text/html");
        assertThat(plain).isNotNull().contains("Aarav Sharma", "Stripe", "https://meet.example.com/room-55");
        assertThat(html).isNotNull().contains("<html", "Aarav Sharma", "Stripe", "Please join 5 minutes early.");
    }

    private String findBodyByContentType(Object content, String targetMimeType) throws Exception {
        if (content instanceof Multipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) {
                BodyPart part = multipart.getBodyPart(i);
                String partType = part.getContentType().toLowerCase();
                if (partType.contains(targetMimeType)) {
                    return part.getContent().toString();
                }
                Object nestedContent = part.getContent();
                if (nestedContent instanceof Multipart) {
                    String found = findBodyByContentType(nestedContent, targetMimeType);
                    if (found != null) {
                        return found;
                    }
                }
            }
        }
        return null;
    }

    @Test
    void sendInterviewRescheduled_andCancelled_useExpectedSubjects() throws Exception {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        when(mailSender.createMimeMessage()).thenAnswer(inv -> newEmptyMimeMessage());

        InterviewNotificationService service = new InterviewNotificationService(
                providerReturning(mailSender),
                templateBuilder,
                true,
                "",
                "smtp.example.com",
                "fallback-sender@jobtrack.example.com"
        );

        service.sendInterviewRescheduled(sampleInterview());
        service.sendInterviewCancelled(sampleInterview());

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender, org.mockito.Mockito.times(2)).send(captor.capture());

        assertThat(captor.getAllValues().get(0).getSubject())
                .isEqualTo("Interview Rescheduled: Backend Engineer at Stripe");
        assertThat(captor.getAllValues().get(0).getFrom()[0].toString())
                .isEqualTo("fallback-sender@jobtrack.example.com");
        assertThat(captor.getAllValues().get(1).getSubject())
                .isEqualTo("Interview Cancelled: Backend Engineer at Stripe");
    }

    @Test
    void sendInterviewScheduled_whenDisabled_skipsSending() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);

        InterviewNotificationService service = new InterviewNotificationService(
                provider,
                templateBuilder,
                false,
                "noreply@jobtrack.example.com",
                "smtp.example.com",
                "smtp-user"
        );

        service.sendInterviewScheduled(sampleInterview());

        verify(provider, never()).getIfAvailable();
        verify(mailSender, never()).send(any(MimeMessage.class));
    }

    @Test
    void sendInterviewScheduled_whenHostBlank_skipsSending() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);

        InterviewNotificationService service = new InterviewNotificationService(
                provider,
                templateBuilder,
                true,
                "noreply@jobtrack.example.com",
                "   ",
                "smtp-user"
        );

        service.sendInterviewScheduled(sampleInterview());

        verify(provider, never()).getIfAvailable();
        verify(mailSender, never()).send(any(MimeMessage.class));
    }

    @Test
    void sendInterviewScheduled_whenMailSenderThrows_swallowsExceptionSafely() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        when(mailSender.createMimeMessage()).thenReturn(newEmptyMimeMessage());
        doThrow(new MailSendException("SMTP authentication failed"))
                .when(mailSender).send(any(MimeMessage.class));

        InterviewNotificationService service = new InterviewNotificationService(
                providerReturning(mailSender),
                templateBuilder,
                true,
                "noreply@jobtrack.example.com",
                "smtp.example.com",
                "smtp-user"
        );

        assertThatCode(() -> service.sendInterviewScheduled(sampleInterview()))
                .doesNotThrowAnyException();
        verify(mailSender).send(any(MimeMessage.class));
    }

    @Test
    void sendInterviewScheduled_whenAuthenticationFails_logsConciseReasonWithoutServerMessage(
            CapturedOutput output
    ) {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        when(mailSender.createMimeMessage()).thenReturn(newEmptyMimeMessage());
        AuthenticationFailedException nested = new AuthenticationFailedException(
                "535-5.7.8 Username and Password not accepted for recruiter@gmail.com"
        );
        doThrow(new MailAuthenticationException("Authentication failed", nested))
                .when(mailSender).send(any(MimeMessage.class));

        InterviewNotificationService service = new InterviewNotificationService(
                providerReturning(mailSender),
                templateBuilder,
                true,
                "noreply@jobtrack.example.com",
                "smtp.gmail.com",
                "recruiter@gmail.com"
        );

        assertThatCode(() -> service.sendInterviewScheduled(sampleInterview()))
                .doesNotThrowAnyException();
        verify(mailSender).send(any(MimeMessage.class));
        assertThat(service.findRootCause(new MailAuthenticationException("Authentication failed", nested)))
                .isSameAs(nested);
        assertThat(output.getOut())
                .contains("Failed to send SCHEDULED interview email notification for interviewId=55")
                .contains("reason=MailAuthenticationException")
                .contains("cause=AuthenticationFailedException")
                .doesNotContain("detail=")
                .doesNotContain("535-5.7.8")
                .doesNotContain("recruiter@gmail.com")
                .doesNotContain("Username and Password not accepted");
    }

    @Test
    void sanitizeErrorMessage_redactsCredentialsEmailsAndAuthPayloads() {
        InterviewNotificationService service = new InterviewNotificationService(
                mock(ObjectProvider.class),
                templateBuilder,
                true,
                "sender@jobtrack.example.com",
                "smtp.gmail.com",
                "myuser@gmail.com"
        );

        String raw = "535-5.7.8 Username and Password not accepted.\n"
                + "user=myuser@gmail.com password=supersecretpass token=abc123 "
                + "AUTH PLAIN bXl1c2VyQGdtYWlsLmNvbQ== other@example.com";

        String sanitized = service.sanitizeErrorMessage(raw);

        assertThat(sanitized)
                .contains("535-5.7.8 Username and Password not accepted.")
                .contains("user=[redacted]")
                .contains("password=[redacted]")
                .contains("token=[redacted]")
                .contains("AUTH PLAIN [redacted]")
                .contains("[redacted-email]")
                .doesNotContain("myuser@gmail.com")
                .doesNotContain("sender@jobtrack.example.com")
                .doesNotContain("other@example.com")
                .doesNotContain("supersecretpass")
                .doesNotContain("abc123")
                .doesNotContain("bXl1c2VyQGdtYWlsLmNvbQ==")
                .doesNotContain("\n");
    }
}
