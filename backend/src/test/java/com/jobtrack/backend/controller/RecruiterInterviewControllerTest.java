package com.jobtrack.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobtrack.backend.config.SecurityConfig;
import com.jobtrack.backend.dto.InterviewRequest;
import com.jobtrack.backend.dto.InterviewResponse;
import com.jobtrack.backend.dto.UpdateInterviewRequest;
import com.jobtrack.backend.dto.UpdateInterviewStatusRequest;
import com.jobtrack.backend.entity.InterviewMode;
import com.jobtrack.backend.entity.InterviewRound;
import com.jobtrack.backend.entity.InterviewStatus;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.exception.ResourceNotFoundException;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(RecruiterInterviewController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class RecruiterInterviewControllerTest {

    private static final Long RECRUITER_A = 1L;
    private static final Long RECRUITER_B = 2L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private InterviewService interviewService;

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

    private InterviewResponse sampleResponse(Long id, InterviewStatus status) {
        return new InterviewResponse(
                id, 100L, 5L, "Backend Engineer", "Stripe",
                10L, "Aarav Sharma", "aarav@example.com",
                RECRUITER_A, "Priya Nair",
                InterviewRound.TECHNICAL,
                LocalDate.now().plusDays(3),
                LocalTime.of(10, 30),
                InterviewMode.ONLINE,
                "https://meet.example.com/room",
                null,
                "Join 5 minutes early",
                status,
                LocalDateTime.of(2026, 12, 19, 22, 20),
                LocalDateTime.of(2026, 12, 19, 22, 20)
        );
    }

    @Test
    void scheduleInterview_withoutToken_returns401() throws Exception {
        mockMvc.perform(post("/api/recruiter/interviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void scheduleInterview_withStudentToken_returns403() throws Exception {
        mockMvc.perform(post("/api/recruiter/interviews")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(10L, "s@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void scheduleInterview_withValidRecruiter_returns201() throws Exception {
        InterviewRequest request = new InterviewRequest(
                100L, InterviewRound.TECHNICAL, LocalDate.now().plusDays(3),
                LocalTime.of(10, 30), InterviewMode.ONLINE,
                "https://meet.example.com/room", null, "Join 5 minutes early"
        );
        when(interviewService.scheduleInterview(eq(RECRUITER_A), any(InterviewRequest.class)))
                .thenReturn(sampleResponse(50L, InterviewStatus.SCHEDULED));

        mockMvc.perform(post("/api/recruiter/interviews")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_A, "a@stripe.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/recruiter/interviews/50"))
                .andExpect(jsonPath("$.id").value(50))
                .andExpect(jsonPath("$.status").value("SCHEDULED"));
    }

    @Test
    void getMyInterviews_returnsRecruiterList() throws Exception {
        when(interviewService.getRecruiterInterviews(RECRUITER_A))
                .thenReturn(List.of(sampleResponse(50L, InterviewStatus.SCHEDULED)));

        mockMvc.perform(get("/api/recruiter/interviews")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_A, "a@stripe.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(50))
                .andExpect(jsonPath("$[0].interviewRound").value("TECHNICAL"));
    }

    @Test
    void updateInterview_returnsRescheduled() throws Exception {
        UpdateInterviewRequest request = new UpdateInterviewRequest(
                InterviewRound.MANAGERIAL, LocalDate.now().plusDays(5),
                LocalTime.of(15, 0), InterviewMode.ONLINE,
                "https://meet.example.com/new", null, "Updated link", null
        );
        when(interviewService.updateInterview(eq(RECRUITER_A), eq(50L), any(UpdateInterviewRequest.class)))
                .thenReturn(sampleResponse(50L, InterviewStatus.RESCHEDULED));

        mockMvc.perform(put("/api/recruiter/interviews/50")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_A, "a@stripe.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESCHEDULED"));
    }

    @Test
    void cancelInterview_whenNotOwned_returns404() throws Exception {
        when(interviewService.cancelInterview(RECRUITER_B, 50L))
                .thenThrow(new ResourceNotFoundException("Interview not found with id: 50"));

        mockMvc.perform(patch("/api/recruiter/interviews/50/cancel")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_B, "b@acme.com")))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateInterviewStatus_returnsCompleted() throws Exception {
        when(interviewService.updateInterviewStatus(
                eq(RECRUITER_A), eq(50L), any(UpdateInterviewStatusRequest.class)
        )).thenReturn(sampleResponse(50L, InterviewStatus.COMPLETED));

        mockMvc.perform(patch("/api/recruiter/interviews/50/status")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_A, "a@stripe.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }
}
