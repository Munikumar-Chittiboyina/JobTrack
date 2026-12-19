package com.jobtrack.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobtrack.backend.config.SecurityConfig;
import com.jobtrack.backend.dto.JobApplicationRequest;
import com.jobtrack.backend.dto.JobApplicationResponse;
import com.jobtrack.backend.entity.ApplicationStatus;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.entity.WorkMode;
import com.jobtrack.backend.exception.ResourceConflictException;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.security.JwtAuthenticationFilter;
import com.jobtrack.backend.security.JwtService;
import com.jobtrack.backend.security.RestAccessDeniedHandler;
import com.jobtrack.backend.security.RestAuthenticationEntryPoint;
import com.jobtrack.backend.service.JobApplicationService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(JobApplicationController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class JobApplicationControllerTest {

    private static final Long STUDENT_A_ID = 1L;
    private static final Long STUDENT_B_ID = 2L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private JobApplicationService service;

    private String bearerToken(Long studentId, String email) {
        Student student = new Student();
        student.setId(studentId);
        student.setEmail(email);
        return "Bearer " + jwtService.generateToken(student);
    }

    private JobApplicationResponse sampleResponse(Long id) {
        return new JobApplicationResponse(
                id,
                null,
                "Stripe",
                "Software Engineer",
                "Bengaluru",
                WorkMode.HYBRID,
                ApplicationStatus.INTERVIEW,
                LocalDate.of(2026, 12, 14),
                "₹24L – ₹32L",
                "https://stripe.com/jobs",
                "Technical round next week",
                LocalDateTime.of(2026, 12, 14, 10, 0),
                LocalDateTime.of(2026, 12, 14, 10, 0)
        );
    }

    private JobApplicationRequest sampleRequest() {
        return new JobApplicationRequest(
                "Stripe",
                "Software Engineer",
                "Bengaluru",
                WorkMode.HYBRID,
                ApplicationStatus.INTERVIEW,
                LocalDate.of(2026, 12, 14),
                "₹24L – ₹32L",
                "https://stripe.com/jobs",
                "Technical round next week"
        );
    }

    @Test
    void getAllApplications_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/applications"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void getAllApplications_withInvalidToken_returns401() throws Exception {
        mockMvc.perform(get("/api/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void getAllApplications_withRecruiterToken_returns403Forbidden() throws Exception {
        Recruiter recruiter = new Recruiter();
        recruiter.setId(5L);
        recruiter.setEmail("priya@stripe.com");
        String recruiterToken = "Bearer " + jwtService.generateRecruiterToken(recruiter);

        mockMvc.perform(get("/api/applications")
                        .header(HttpHeaders.AUTHORIZATION, recruiterToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void getAllApplications_withValidToken_scopesToAuthenticatedStudent() throws Exception {
        when(service.getAllApplications(STUDENT_A_ID, "stripe", "INTERVIEW"))
                .thenReturn(List.of(sampleResponse(1L)));

        mockMvc.perform(get("/api/applications")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(STUDENT_A_ID, "a@example.com"))
                        .param("search", "stripe")
                        .param("status", "INTERVIEW"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].companyName").value("Stripe"));
    }

    @Test
    void getApplicationById_whenOwnedByAnotherStudent_returns404() throws Exception {
        when(service.getApplicationById(STUDENT_B_ID, 1L))
                .thenThrow(new ResourceNotFoundException("Job application not found with id: 1"));

        mockMvc.perform(get("/api/applications/1")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(STUDENT_B_ID, "b@example.com")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void createApplication_returns201AndLocationHeader() throws Exception {
        when(service.createApplication(eq(STUDENT_A_ID), any(JobApplicationRequest.class)))
                .thenReturn(sampleResponse(10L));

        mockMvc.perform(post("/api/applications")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(STUDENT_A_ID, "a@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleRequest())))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/applications/10"))
                .andExpect(jsonPath("$.id").value(10));
    }

    @Test
    void createApplication_withInvalidFields_returns400() throws Exception {
        JobApplicationRequest invalid = new JobApplicationRequest(
                "", " ", null, null, null, null, null, "ftp://bad-url", null
        );

        mockMvc.perform(post("/api/applications")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(STUDENT_A_ID, "a@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.companyName").exists())
                .andExpect(jsonPath("$.fieldErrors.jobUrl").exists());
    }

    @Test
    void updateApplication_returnsOkForOwner() throws Exception {
        when(service.updateApplication(eq(STUDENT_A_ID), eq(1L), any(JobApplicationRequest.class)))
                .thenReturn(sampleResponse(1L));

        mockMvc.perform(put("/api/applications/1")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(STUDENT_A_ID, "a@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleRequest())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void deleteApplication_returns204ForOwner() throws Exception {
        doNothing().when(service).deleteApplication(STUDENT_A_ID, 1L);

        mockMvc.perform(delete("/api/applications/1")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(STUDENT_A_ID, "a@example.com")))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteApplication_whenOwnedByAnotherStudent_returns404() throws Exception {
        doThrow(new ResourceNotFoundException("Job application not found with id: 1"))
                .when(service).deleteApplication(STUDENT_B_ID, 1L);

        mockMvc.perform(delete("/api/applications/1")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(STUDENT_B_ID, "b@example.com")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void deleteApplication_whenBlockedByScheduledInterviews_returns409() throws Exception {
        doThrow(new ResourceConflictException(
                "This application cannot be deleted because interviews have already been scheduled for it"
        )).when(service).deleteApplication(STUDENT_A_ID, 1L);

        mockMvc.perform(delete("/api/applications/1")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(STUDENT_A_ID, "a@example.com")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(
                        "This application cannot be deleted because interviews have already been scheduled for it"
                ));
    }
}
