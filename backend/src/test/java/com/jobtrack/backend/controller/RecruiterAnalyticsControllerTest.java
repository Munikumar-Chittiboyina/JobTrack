package com.jobtrack.backend.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jobtrack.backend.config.SecurityConfig;
import com.jobtrack.backend.dto.RecruiterAnalyticsResponse;
import com.jobtrack.backend.dto.RecruiterAnalyticsResponse.JobPostingStatItem;
import com.jobtrack.backend.dto.RecruiterAnalyticsResponse.JobStatusBreakdownItem;
import com.jobtrack.backend.dto.RecruiterAnalyticsResponse.MonthlyTrendItem;
import com.jobtrack.backend.dto.RecruiterAnalyticsResponse.StatusBreakdownItem;
import com.jobtrack.backend.entity.ApplicationStatus;
import com.jobtrack.backend.entity.JobStatus;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.security.JwtAuthenticationFilter;
import com.jobtrack.backend.security.JwtService;
import com.jobtrack.backend.security.RestAccessDeniedHandler;
import com.jobtrack.backend.security.RestAuthenticationEntryPoint;
import com.jobtrack.backend.service.RecruiterAnalyticsService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(RecruiterAnalyticsController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class RecruiterAnalyticsControllerTest {

    private static final Long RECRUITER_ID = 7L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private RecruiterAnalyticsService analyticsService;

    private String recruiterBearer(Long id, String email) {
        Recruiter r = new Recruiter();
        r.setId(id);
        r.setEmail(email);
        return "Bearer " + jwtService.generateRecruiterToken(r);
    }

    private String studentBearer(Long id, String email) {
        Student s = new Student();
        s.setId(id);
        s.setEmail(email);
        return "Bearer " + jwtService.generateToken(s);
    }

    private RecruiterAnalyticsResponse sampleAnalytics(int months) {
        return new RecruiterAnalyticsResponse(
                months,
                4,
                2,
                1,
                1,
                12,
                4,
                2,
                3,
                3,
                5,
                1,
                58,
                33,
                17,
                List.of(
                        new StatusBreakdownItem(ApplicationStatus.APPLIED, 3, 25),
                        new StatusBreakdownItem(ApplicationStatus.SHORTLISTED, 4, 33),
                        new StatusBreakdownItem(ApplicationStatus.SELECTED, 2, 17),
                        new StatusBreakdownItem(ApplicationStatus.REJECTED, 3, 25)
                ),
                List.of(
                        new MonthlyTrendItem("2026-12", "Dec", 12, 6, 2)
                ),
                List.of(
                        new JobStatusBreakdownItem(JobStatus.PUBLISHED, 2, 50),
                        new JobStatusBreakdownItem(JobStatus.DRAFT, 1, 25),
                        new JobStatusBreakdownItem(JobStatus.CLOSED, 1, 25)
                ),
                List.of(
                        new JobPostingStatItem(11L, "Java Developer", JobStatus.PUBLISHED, 8)
                )
        );
    }

    @Test
    void getRecruiterAnalytics_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/recruiter/analytics"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getRecruiterAnalytics_withStudentToken_returns403() throws Exception {
        mockMvc.perform(get("/api/recruiter/analytics")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(10L, "student@example.com")))
                .andExpect(status().isForbidden());
    }

    @Test
    void getRecruiterAnalytics_withRecruiterToken_returns200AndPayload() throws Exception {
        when(analyticsService.getRecruiterAnalytics(RECRUITER_ID, 6)).thenReturn(sampleAnalytics(6));

        mockMvc.perform(get("/api/recruiter/analytics")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_ID, "r@acme.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monthsWindow").value(6))
                .andExpect(jsonPath("$.totalJobsPosted").value(4))
                .andExpect(jsonPath("$.publishedJobs").value(2))
                .andExpect(jsonPath("$.totalApplications").value(12))
                .andExpect(jsonPath("$.shortlistedCandidates").value(4))
                .andExpect(jsonPath("$.selectedCandidates").value(2))
                .andExpect(jsonPath("$.rejectedCandidates").value(3))
                .andExpect(jsonPath("$.interviewsScheduled").value(3))
                .andExpect(jsonPath("$.applicationStatusBreakdown[0].status").value("APPLIED"))
                .andExpect(jsonPath("$.monthlyApplicationTrends[0].monthKey").value("2026-12"))
                .andExpect(jsonPath("$.jobPostingStats[0].jobTitle").value("Java Developer"));

        verify(analyticsService).getRecruiterAnalytics(RECRUITER_ID, 6);
    }

    @Test
    void getRecruiterAnalytics_forwardsCustomMonthsParam() throws Exception {
        when(analyticsService.getRecruiterAnalytics(RECRUITER_ID, 12)).thenReturn(sampleAnalytics(12));

        mockMvc.perform(get("/api/recruiter/analytics?months=12")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_ID, "r@acme.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monthsWindow").value(12));

        verify(analyticsService).getRecruiterAnalytics(RECRUITER_ID, 12);
    }

    @Test
    void getRecruiterAnalytics_withInvalidMonths_returns400() throws Exception {
        when(analyticsService.getRecruiterAnalytics(RECRUITER_ID, 99))
                .thenThrow(new IllegalArgumentException("months must be between 1 and 24"));

        mockMvc.perform(get("/api/recruiter/analytics?months=99")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_ID, "r@acme.com")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownRecruiterAnalyticsRoute_returns404InsteadOf500() throws Exception {
        mockMvc.perform(get("/api/recruiter/analytics/non-existent")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_ID, "r@acme.com")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Endpoint not found: /api/recruiter/analytics/non-existent"));
    }
}
