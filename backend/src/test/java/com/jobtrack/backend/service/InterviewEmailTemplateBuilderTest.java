package com.jobtrack.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.jobtrack.backend.entity.Interview;
import com.jobtrack.backend.entity.InterviewMode;
import com.jobtrack.backend.entity.InterviewRound;
import com.jobtrack.backend.entity.InterviewStatus;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.service.InterviewEmailTemplateBuilder.EmailContent;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class InterviewEmailTemplateBuilderTest {

    private final InterviewEmailTemplateBuilder builder = new InterviewEmailTemplateBuilder();

    private Interview onlineInterview() {
        Student student = new Student();
        student.setFullName("Aarav Sharma");
        student.setEmail("aarav@example.com");

        Interview interview = new Interview();
        interview.setId(42L);
        interview.setStudent(student);
        interview.setJobTitle("Backend Engineer");
        interview.setCompanyName("Stripe");
        interview.setInterviewRound(InterviewRound.TECHNICAL);
        interview.setInterviewDate(LocalDate.of(2026, 5, 18));
        interview.setInterviewTime(LocalTime.of(14, 30));
        interview.setInterviewMode(InterviewMode.ONLINE);
        interview.setMeetingLink("https://meet.example.com/stripe-tech");
        interview.setInstructions("Keep your portfolio and IDE ready.");
        interview.setStatus(InterviewStatus.SCHEDULED);
        return interview;
    }

    @Test
    void buildScheduledEmail_containsAllRequiredDetailsInHtmlAndPlainText() {
        EmailContent content = builder.buildScheduledEmail(onlineInterview());

        assertThat(content.subject()).isEqualTo("Interview Scheduled: Backend Engineer at Stripe");

        for (String body : new String[]{content.plainTextBody(), content.htmlBody()}) {
            assertThat(body).contains("Aarav Sharma");
            assertThat(body).contains("Backend Engineer");
            assertThat(body).contains("Stripe");
            assertThat(body).contains("Technical");
            assertThat(body).contains("18 May 2026 at 02:30 PM");
            assertThat(body).contains("Online");
            assertThat(body).contains("https://meet.example.com/stripe-tech");
            assertThat(body).contains("Keep your portfolio and IDE ready.");
        }
        assertThat(content.htmlBody()).contains("href=\"https://meet.example.com/stripe-tech\"");
    }

    @Test
    void buildRescheduledEmail_handlesOfflineLocationAndMissingInstructions() {
        Interview interview = onlineInterview();
        interview.setInterviewRound(InterviewRound.MANAGERIAL);
        interview.setInterviewMode(InterviewMode.OFFLINE);
        interview.setMeetingLink(null);
        interview.setLocation("Stripe HQ, Indiranagar, Bengaluru");
        interview.setInstructions("   ");
        interview.setStatus(InterviewStatus.RESCHEDULED);

        EmailContent content = builder.buildRescheduledEmail(interview);

        assertThat(content.subject()).isEqualTo("Interview Rescheduled: Backend Engineer at Stripe");
        assertThat(content.plainTextBody())
                .contains("RESCHEDULED")
                .contains("Managerial")
                .contains("Offline")
                .contains("Stripe HQ, Indiranagar, Bengaluru")
                .contains("None provided");
        assertThat(content.htmlBody())
                .contains("RESCHEDULED")
                .contains("Location")
                .contains("Stripe HQ, Indiranagar, Bengaluru")
                .contains("None provided");
    }

    @Test
    void buildCancelledEmail_includesCancelledBannerAndEscapesHtml() {
        Interview interview = onlineInterview();
        interview.getStudent().setFullName("Aarav <script>alert(1)</script>");
        interview.setInstructions("Use <img src=x onerror=alert(1)> cautiously");
        interview.setMeetingLink("javascript:alert(1)");
        interview.setStatus(InterviewStatus.CANCELLED);

        EmailContent content = builder.buildCancelledEmail(interview);

        assertThat(content.subject()).isEqualTo("Interview Cancelled: Backend Engineer at Stripe");
        assertThat(content.htmlBody())
                .contains("CANCELLED")
                .contains("&lt;script&gt;alert(1)&lt;/script&gt;")
                .contains("&lt;img src=x onerror=alert(1)&gt;")
                .doesNotContain("<script>")
                .doesNotContain("<img ")
                .doesNotContain("href=\"javascript:");
    }
}
