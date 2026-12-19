package com.jobtrack.backend.service;

import com.jobtrack.backend.entity.Interview;
import com.jobtrack.backend.entity.InterviewMode;
import com.jobtrack.backend.entity.InterviewRound;
import com.jobtrack.backend.entity.Student;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

@Component
public class InterviewEmailTemplateBuilder {

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter TIME_FORMATTER =
            DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH);

    public record EmailContent(String subject, String plainTextBody, String htmlBody) {
    }

    public EmailContent buildScheduledEmail(Interview interview) {
        String subject = "Interview Scheduled: " + safeText(interview.getJobTitle(), "Role")
                + " at " + safeText(interview.getCompanyName(), "Company");
        return buildEmail(
                interview,
                subject,
                "SCHEDULED",
                "#4f46e5",
                "#eef2ff",
                "Your interview has been scheduled",
                "Great news! An interview has been scheduled for your job application. "
                        + "Please review the details below and join or arrive on time."
        );
    }

    public EmailContent buildRescheduledEmail(Interview interview) {
        String subject = "Interview Rescheduled: " + safeText(interview.getJobTitle(), "Role")
                + " at " + safeText(interview.getCompanyName(), "Company");
        return buildEmail(
                interview,
                subject,
                "RESCHEDULED",
                "#b45309",
                "#fef3c7",
                "Your interview has been rescheduled",
                "Your interview schedule has been updated by the recruiter. "
                        + "Please review the updated details below."
        );
    }

    public EmailContent buildCancelledEmail(Interview interview) {
        String subject = "Interview Cancelled: " + safeText(interview.getJobTitle(), "Role")
                + " at " + safeText(interview.getCompanyName(), "Company");
        return buildEmail(
                interview,
                subject,
                "CANCELLED",
                "#b91c1c",
                "#fee2e2",
                "Your interview has been cancelled",
                "The interview listed below has been cancelled by the recruiter. "
                        + "You can check your JobTrack portal for any further updates."
        );
    }

    private EmailContent buildEmail(
            Interview interview,
            String subject,
            String badgeLabel,
            String badgeTextColor,
            String badgeBackgroundColor,
            String heading,
            String introMessage
    ) {
        Student student = interview.getStudent();
        String studentName = safeText(student != null ? student.getFullName() : null, "Candidate");
        String jobTitle = safeText(interview.getJobTitle(), "Not specified");
        String companyName = safeText(interview.getCompanyName(), "Not specified");
        String roundLabel = formatRound(interview.getInterviewRound());
        String dateText = interview.getInterviewDate() != null
                ? interview.getInterviewDate().format(DATE_FORMATTER)
                : "Not specified";
        String timeText = interview.getInterviewTime() != null
                ? interview.getInterviewTime().format(TIME_FORMATTER)
                : "Not specified";
        String dateTimeText = dateText + " at " + timeText;
        String modeLabel = formatMode(interview.getInterviewMode());

        boolean isOnline = interview.getInterviewMode() == InterviewMode.ONLINE;
        String venueLabel = isOnline ? "Meeting Link" : "Location";
        String rawVenueValue = isOnline ? interview.getMeetingLink() : interview.getLocation();
        String venueValue = safeText(rawVenueValue, "Not specified");
        String instructions = safeText(interview.getInstructions(), "None provided");

        String plainText = buildPlainText(
                studentName,
                badgeLabel,
                introMessage,
                jobTitle,
                companyName,
                roundLabel,
                dateTimeText,
                modeLabel,
                venueLabel,
                venueValue,
                instructions
        );

        String venueHtml = buildVenueHtml(isOnline, rawVenueValue, venueValue);
        String html = buildHtml(
                badgeLabel,
                badgeTextColor,
                badgeBackgroundColor,
                heading,
                studentName,
                introMessage,
                jobTitle,
                companyName,
                roundLabel,
                dateTimeText,
                modeLabel,
                venueLabel,
                venueHtml,
                instructions
        );

        return new EmailContent(subject, plainText, html);
    }

    private String buildPlainText(
            String studentName,
            String statusLabel,
            String introMessage,
            String jobTitle,
            String companyName,
            String roundLabel,
            String dateTimeText,
            String modeLabel,
            String venueLabel,
            String venueValue,
            String instructions
    ) {
        return """
                Hello %s,

                [%s] %s

                Interview Details:
                - Job Title: %s
                - Company: %s
                - Interview Round: %s
                - Date & Time: %s
                - Interview Mode: %s
                - %s: %s
                - Additional Instructions: %s

                Please log in to JobTrack to view your latest interview status.

                Best regards,
                JobTrack Team
                """.formatted(
                studentName,
                statusLabel,
                introMessage,
                jobTitle,
                companyName,
                roundLabel,
                dateTimeText,
                modeLabel,
                venueLabel,
                venueValue,
                instructions
        );
    }

    private String buildHtml(
            String badgeLabel,
            String badgeTextColor,
            String badgeBackgroundColor,
            String heading,
            String studentName,
            String introMessage,
            String jobTitle,
            String companyName,
            String roundLabel,
            String dateTimeText,
            String modeLabel,
            String venueLabel,
            String venueHtml,
            String instructions
    ) {
        String safeBadge = escape(badgeLabel);
        String safeHeading = escape(heading);
        String safeStudentName = escape(studentName);
        String safeIntro = escape(introMessage);
        String safeJobTitle = escape(jobTitle);
        String safeCompany = escape(companyName);
        String safeRound = escape(roundLabel);
        String safeDateTime = escape(dateTimeText);
        String safeMode = escape(modeLabel);
        String safeVenueLabel = escape(venueLabel);
        String safeInstructions = escape(instructions).replace("\n", "<br/>");

        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>%s</title>
                </head>
                <body style="margin:0;padding:0;background-color:#f4f6fb;font-family:Inter,Arial,Helvetica,sans-serif;color:#1e293b;">
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="padding:32px 16px;">
                    <tr>
                      <td align="center">
                        <table role="presentation" width="600" cellpadding="0" cellspacing="0" style="max-width:600px;width:100%%;background-color:#ffffff;border-radius:12px;border:1px solid #e2e8f0;overflow:hidden;">
                          <tr>
                            <td style="background:linear-gradient(135deg,#2563eb,#4f46e5);padding:24px 28px;color:#ffffff;">
                              <div style="font-size:20px;font-weight:700;letter-spacing:-0.01em;">JobTrack</div>
                              <div style="font-size:13px;opacity:0.9;margin-top:4px;">Smart Job Application Tracker</div>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:28px;">
                              <span style="display:inline-block;padding:4px 12px;border-radius:999px;background-color:%s;color:%s;font-size:12px;font-weight:700;letter-spacing:0.04em;">
                                %s
                              </span>
                              <h1 style="margin:14px 0 8px 0;font-size:22px;line-height:1.3;color:#0f172a;">%s</h1>
                              <p style="margin:0 0 12px 0;font-size:15px;line-height:1.6;color:#334155;">Hello <strong>%s</strong>,</p>
                              <p style="margin:0 0 22px 0;font-size:14px;line-height:1.6;color:#475569;">%s</p>

                              <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="border:1px solid #e2e8f0;border-radius:8px;border-collapse:separate;overflow:hidden;">
                                <tr style="background-color:#f8fafc;">
                                  <td style="padding:12px 16px;font-size:13px;font-weight:600;color:#475569;width:36%%;border-bottom:1px solid #e2e8f0;">Job Title</td>
                                  <td style="padding:12px 16px;font-size:14px;color:#0f172a;border-bottom:1px solid #e2e8f0;">%s</td>
                                </tr>
                                <tr>
                                  <td style="padding:12px 16px;font-size:13px;font-weight:600;color:#475569;border-bottom:1px solid #e2e8f0;">Company</td>
                                  <td style="padding:12px 16px;font-size:14px;color:#0f172a;border-bottom:1px solid #e2e8f0;">%s</td>
                                </tr>
                                <tr style="background-color:#f8fafc;">
                                  <td style="padding:12px 16px;font-size:13px;font-weight:600;color:#475569;border-bottom:1px solid #e2e8f0;">Interview Round</td>
                                  <td style="padding:12px 16px;font-size:14px;color:#0f172a;border-bottom:1px solid #e2e8f0;">%s</td>
                                </tr>
                                <tr>
                                  <td style="padding:12px 16px;font-size:13px;font-weight:600;color:#475569;border-bottom:1px solid #e2e8f0;">Date &amp; Time</td>
                                  <td style="padding:12px 16px;font-size:14px;font-weight:600;color:#0f172a;border-bottom:1px solid #e2e8f0;">%s</td>
                                </tr>
                                <tr style="background-color:#f8fafc;">
                                  <td style="padding:12px 16px;font-size:13px;font-weight:600;color:#475569;border-bottom:1px solid #e2e8f0;">Interview Mode</td>
                                  <td style="padding:12px 16px;font-size:14px;color:#0f172a;border-bottom:1px solid #e2e8f0;">%s</td>
                                </tr>
                                <tr>
                                  <td style="padding:12px 16px;font-size:13px;font-weight:600;color:#475569;border-bottom:1px solid #e2e8f0;">%s</td>
                                  <td style="padding:12px 16px;font-size:14px;color:#0f172a;border-bottom:1px solid #e2e8f0;">%s</td>
                                </tr>
                                <tr style="background-color:#f8fafc;">
                                  <td style="padding:12px 16px;font-size:13px;font-weight:600;color:#475569;vertical-align:top;">Additional Instructions</td>
                                  <td style="padding:12px 16px;font-size:14px;line-height:1.5;color:#334155;">%s</td>
                                </tr>
                              </table>

                              <p style="margin:22px 0 0 0;font-size:13px;line-height:1.6;color:#64748b;">
                                You can view your full interview schedule and latest application status in the JobTrack Student Portal.
                              </p>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:16px 28px;background-color:#f8fafc;border-top:1px solid #e2e8f0;font-size:12px;color:#94a3b8;">
                              This is an automated notification from JobTrack. Please do not reply directly to this email.
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(
                safeHeading,
                badgeBackgroundColor,
                badgeTextColor,
                safeBadge,
                safeHeading,
                safeStudentName,
                safeIntro,
                safeJobTitle,
                safeCompany,
                safeRound,
                safeDateTime,
                safeMode,
                safeVenueLabel,
                venueHtml,
                safeInstructions
        );
    }

    private String buildVenueHtml(boolean isOnline, String rawVenueValue, String fallbackVenueValue) {
        if (isOnline && isSafeHttpUrl(rawVenueValue)) {
            String safeUrl = escape(rawVenueValue.trim());
            return "<a href=\"" + safeUrl
                    + "\" style=\"color:#2563eb;text-decoration:underline;word-break:break-all;\">"
                    + safeUrl + "</a>";
        }
        return escape(fallbackVenueValue);
    }

    private boolean isSafeHttpUrl(String value) {
        if (value == null) {
            return false;
        }
        String lower = value.trim().toLowerCase(Locale.ROOT);
        return lower.startsWith("https://") || lower.startsWith("http://");
    }

    private String formatRound(InterviewRound round) {
        if (round == null) {
            return "Not specified";
        }
        return switch (round) {
            case TECHNICAL -> "Technical";
            case HR -> "HR";
            case MANAGERIAL -> "Managerial";
            case FINAL -> "Final";
        };
    }

    private String formatMode(InterviewMode mode) {
        if (mode == null) {
            return "Not specified";
        }
        return switch (mode) {
            case ONLINE -> "Online";
            case OFFLINE -> "Offline";
        };
    }

    private String safeText(String value, String fallback) {
        if (value == null) {
            return fallback;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? fallback : trimmed;
    }

    private String escape(String value) {
        return HtmlUtils.htmlEscape(value == null ? "" : value);
    }
}
