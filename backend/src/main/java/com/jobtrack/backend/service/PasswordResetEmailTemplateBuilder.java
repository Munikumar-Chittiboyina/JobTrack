package com.jobtrack.backend.service;

import com.jobtrack.backend.entity.UserRole;
import java.net.URI;
import java.util.Locale;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

@Component
public class PasswordResetEmailTemplateBuilder {

    public record ResetEmailContent(String subject, String plainTextBody, String htmlBody) {
    }

    public ResetEmailContent buildResetEmail(
            String recipientName,
            UserRole accountType,
            String resetLink,
            int expirationMinutes
    ) {
        String portalLabel = accountType == UserRole.RECRUITER
                ? "Recruiter Portal"
                : "Student Portal";
        String safeName = normalizeText(recipientName, "there");
        String safeLink = normalizeText(resetLink, "");
        String subject = "Reset your JobTrack " + portalLabel + " password";

        String plainText = """
                Hello %s,

                We received a request to reset the password for your JobTrack %s account.

                Use the link below to set a new password (this link expires in %d minutes and can only be used once):
                %s

                If you did not request a password reset, you can safely ignore this email. Your existing password has not changed.

                For your security, JobTrack will never ask for or email your password.

                Best regards,
                JobTrack Team
                """.formatted(safeName, portalLabel, expirationMinutes, safeLink);

        String escapedName = HtmlUtils.htmlEscape(safeName);
        String escapedPortal = HtmlUtils.htmlEscape(portalLabel);
        String escapedLink = HtmlUtils.htmlEscape(safeLink);
        String buttonHtml = isSafeHttpUrl(safeLink)
                ? """
                  <table role="presentation" cellpadding="0" cellspacing="0" border="0" style="margin:24px 0;">
                    <tr>
                      <td align="center" bgcolor="#2563eb" style="border-radius:8px;background-color:#2563eb;">
                        <a href="%s" target="_blank" rel="noopener noreferrer" style="display:inline-block;padding:12px 24px;border-radius:8px;background-color:#2563eb;color:#ffffff;font-family:Inter,Arial,Helvetica,sans-serif;font-size:14px;font-weight:600;text-decoration:none;line-height:1.2;">Reset Password</a>
                      </td>
                    </tr>
                  </table>
                  <p style="margin:0 0 8px 0;font-size:13px;color:#475569;">
                    If the button does not work, copy and paste this link into your browser:
                  </p>
                  <p style="margin:0 0 20px 0;font-size:13px;word-break:break-all;">
                    <a href="%s" target="_blank" rel="noopener noreferrer" style="color:#2563eb;text-decoration:underline;">%s</a>
                  </p>
                  """.formatted(escapedLink, escapedLink, escapedLink)
                : "<p style=\"margin:16px 0;font-size:13px;color:#475569;\">" + escapedLink + "</p>";

        String html = """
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
                              <div style="font-size:13px;opacity:0.9;margin-top:4px;">%s · Password Reset</div>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:28px;">
                              <span style="display:inline-block;padding:4px 12px;border-radius:999px;background-color:#eef2ff;color:#4f46e5;font-size:12px;font-weight:700;letter-spacing:0.04em;">
                                SECURITY REQUEST
                              </span>
                              <h1 style="margin:14px 0 8px 0;font-size:22px;line-height:1.3;color:#0f172a;">
                                Reset your password
                              </h1>
                              <p style="margin:0 0 12px 0;font-size:15px;line-height:1.6;color:#334155;">
                                Hello <strong>%s</strong>,
                              </p>
                              <p style="margin:0 0 12px 0;font-size:14px;line-height:1.6;color:#475569;">
                                We received a request to reset the password for your JobTrack <strong>%s</strong> account.
                                This link is single-use and expires in <strong>%d minutes</strong>.
                              </p>
                              %s
                              <div style="padding:14px 16px;border-radius:8px;background-color:#f8fafc;border:1px solid #e2e8f0;font-size:13px;line-height:1.5;color:#475569;">
                                If you did not request this reset, you can safely ignore this email. Your existing password remains unchanged.
                              </div>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:16px 28px;background-color:#f8fafc;border-top:1px solid #e2e8f0;font-size:12px;color:#94a3b8;">
                              This is an automated security notification from JobTrack. Never share this reset link with anyone.
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(
                HtmlUtils.htmlEscape(subject),
                escapedPortal,
                escapedName,
                escapedPortal,
                expirationMinutes,
                buttonHtml
        );

        return new ResetEmailContent(subject, plainText, html);
    }

    private boolean isSafeHttpUrl(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        try {
            URI uri = URI.create(value.trim());
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null || host.isBlank()) {
                return false;
            }
            String lowerScheme = scheme.toLowerCase(Locale.ROOT);
            return lowerScheme.equals("https") || lowerScheme.equals("http");
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private String normalizeText(String value, String fallback) {
        if (value == null) {
            return fallback;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? fallback : trimmed;
    }
}
