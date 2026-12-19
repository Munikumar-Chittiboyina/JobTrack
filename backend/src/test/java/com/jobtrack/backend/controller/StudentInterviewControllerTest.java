package com.jobtrack.backend.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jobtrack.backend.config.SecurityConfig;
import com.jobtrack.backend.dto.InterviewResponse;
import com.jobtrack.backend.entity.InterviewMode;
import com.jobtrack.backend.entity.InterviewRound;
import com.jobtrack.backend.entity.InterviewStatus;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.security.JwtAuthenticationFilter;
import com.jobtrack.backend.security.JwtService;
import com.jobtrack.backend.security.RestAccessDeniedHandler;
import com.jobtrack.backend.security.RestAuthenticationEntryPoint;
import com.jobtrack.backend.service.InterviewService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(StudentInterviewController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class StudentInterviewControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private InterviewService interviewService;

    private String studentBearer(Long id, String email) {
        Student s = new Student();
        s.setId(id);
        s.setEmail(email);
        return "Bearer " + jwtService.generateToken(s);
    }

    private String recruiterBearer(Long id, String email) {
        Recruiter r = new Recruiter();
        r.setId(id);
        r.setEmail(email);
        return "Bearer " + jwtService.generateRecruiterToken(r);
    }

    @Test
    void getMyInterviews_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/student/interviews"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getMyInterviews_withRecruiterToken_returns403() throws Exception {
        mockMvc.perform(get("/api/student/interviews")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(1L, "r@stripe.com")))
                .andExpect(status().isForbidden());
    }

    @Test
    void getMyInterviews_withStudentToken_returnsList() throws Exception {
        InterviewResponse response = new InterviewResponse(
                50L, 100L, 5L, "Backend Engineer", "Stripe",
                10L, "Aarav Sharma", "aarav@example.com",
                1L, "Priya Nair",
                InterviewRound.TECHNICAL,
                LocalDate.now().plusDays(3),
                LocalTime.of(10, 30),
                InterviewMode.ONLINE,
                "https://meet.example.com/room",
                null,
                "Be ready for live coding.",
                InterviewStatus.SCHEDULED,
                LocalDateTime.of(2026, 12, 19, 22, 20),
                LocalDateTime.of(2026, 12, 19, 22, 20)
        );
        when(interviewService.getStudentInterviews(10L)).thenReturn(List.of(response));

        mockMvc.perform(get("/api/student/interviews")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(10L, "aarav@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(50))
                .andExpect(jsonPath("$[0].companyName").value("Stripe"))
                .andExpect(jsonPath("$[0].interviewMode").value("ONLINE"))
                .andExpect(jsonPath("$[0].status").value("SCHEDULED"));
    }
}
