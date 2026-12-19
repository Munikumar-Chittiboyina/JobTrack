package com.jobtrack.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.jobtrack.backend.entity.UserRole;
import com.jobtrack.backend.service.PasswordResetEmailTemplateBuilder.ResetEmailContent;
import org.junit.jupiter.api.Test;

class PasswordResetEmailTemplateBuilderTest {

    private final PasswordResetEmailTemplateBuilder builder = new PasswordResetEmailTemplateBuilder();

    @Test
    void buildResetEmail_forStudent_containsLinkPortalExpiryAndSecurityNotice() {
        String link = "http://localhost:5173/?resetToken=abc123&portal=student";
        ResetEmailContent content = builder.buildResetEmail("Aarav Sharma", UserRole.STUDENT, link, 15);

        assertThat(content.subject()).isEqualTo("Reset your JobTrack Student Portal password");
        assertThat(content.plainTextBody())
                .contains("Aarav Sharma", "Student Portal", "15 minutes", link, "safely ignore");
        assertThat(content.htmlBody())
                .contains(
                        "Aarav Sharma",
                        "Student Portal",
                        "15 minutes",
                        "bgcolor=\"#2563eb\"",
                        "href=\"http://localhost:5173/?resetToken=abc123&amp;portal=student\"",
                        "target=\"_blank\"",
                        "rel=\"noopener noreferrer\"",
                        ">Reset Password</a>"
                )
                .doesNotContain("linear-gradient(135deg,#2563eb,#4f46e5);color:#ffffff;font-size:14px");
    }

    @Test
    void buildResetEmail_rejectsMalformedOrMissingSchemeUrlsAsButton() {
        for (String invalidUrl : new String[]{"localhost:5173/?resetToken=abc", "http://", "ftp://example.com"}) {
            ResetEmailContent content = builder.buildResetEmail(
                    "Aarav Sharma",
                    UserRole.STUDENT,
                    invalidUrl,
                    15
            );
            assertThat(content.htmlBody()).doesNotContain("target=\"_blank\"");
            assertThat(content.htmlBody()).doesNotContain("href=\"" + invalidUrl);
        }
    }

    @Test
    void buildResetEmail_forRecruiter_escapesHtmlAndBlocksUnsafeUrls() {
        ResetEmailContent content = builder.buildResetEmail(
                "Priya <script>alert(1)</script>",
                UserRole.RECRUITER,
                "javascript:alert(1)",
                15
        );

        assertThat(content.subject()).isEqualTo("Reset your JobTrack Recruiter Portal password");
        assertThat(content.htmlBody())
                .contains("Recruiter Portal")
                .contains("&lt;script&gt;alert(1)&lt;/script&gt;")
                .doesNotContain("<script>")
                .doesNotContain("href=\"javascript:");
    }
}
