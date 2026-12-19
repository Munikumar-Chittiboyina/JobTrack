package com.jobtrack.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobtrack.backend.config.SecurityConfig;
import com.jobtrack.backend.dto.JobRequest;
import com.jobtrack.backend.dto.JobResponse;
import com.jobtrack.backend.entity.JobStatus;
import com.jobtrack.backend.entity.JobType;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.entity.WorkMode;
import com.jobtrack.backend.exception.ResourceConflictException;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.security.JwtAuthenticationFilter;
import com.jobtrack.backend.security.JwtService;
import com.jobtrack.backend.security.RestAccessDeniedHandler;
import com.jobtrack.backend.security.RestAuthenticationEntryPoint;
import com.jobtrack.backend.service.JobService;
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

@WebMvcTest(RecruiterJobController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class RecruiterJobControllerTest {

    private static final Long RECRUITER_A = 1L;
    private static final Long RECRUITER_B = 2L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private JobService jobService;

    private String recruiterBearer(Long id, String email) {
        Recruiter recruiter = new Recruiter();
        recruiter.setId(id);
        recruiter.setEmail(email);
        return "Bearer " + jwtService.generateRecruiterToken(recruiter);
    }

    private String studentBearer(Long id, String email) {
        Student student = new Student();
        student.setId(id);
        student.setEmail(email);
        return "Bearer " + jwtService.generateToken(student);
    }

    private JobResponse sampleResponse(Long id, JobStatus status) {
        return new JobResponse(
                id,
                "Backend Engineer",
                "Stripe",
                "Bengaluru",
                WorkMode.HYBRID,
                JobType.FULL_TIME,
                "2-4 years",
                "₹22L – ₹30L",
                "Build reliable REST APIs.",
                "Java 21, Spring Boot, MySQL",
                LocalDate.now().plusDays(30),
                status,
                LocalDateTime.of(2026, 12, 19, 21, 0),
                LocalDateTime.of(2026, 12, 19, 21, 0),
                RECRUITER_A,
                "Priya Nair",
                "Technical Recruiter"
        );
    }

    private JobRequest sampleRequest() {
        return new JobRequest(
                "Backend Engineer",
                "Stripe",
                "Bengaluru",
                WorkMode.HYBRID,
                JobType.FULL_TIME,
                "2-4 years",
                "₹22L – ₹30L",
                "Build reliable REST APIs.",
                "Java 21, Spring Boot, MySQL",
                LocalDate.now().plusDays(30),
                JobStatus.DRAFT
        );
    }

    @Test
    void getMyJobs_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/recruiter/jobs"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void getMyJobs_withStudentToken_returns403Forbidden() throws Exception {
        mockMvc.perform(get("/api/recruiter/jobs")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(1L, "s@example.com")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void createJob_returns201AndLocationHeader() throws Exception {
        when(jobService.createJob(eq(RECRUITER_A), any(JobRequest.class)))
                .thenReturn(sampleResponse(10L, JobStatus.DRAFT));

        mockMvc.perform(post("/api/recruiter/jobs")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_A, "a@stripe.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleRequest())))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/recruiter/jobs/10"))
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.recruiterId").value(1))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void createJob_withInvalidFieldsAndPastDeadline_returns400() throws Exception {
        JobRequest invalid = new JobRequest(
                "", "", null, null, null, null, null, "", null,
                LocalDate.now().minusDays(2), null
        );

        mockMvc.perform(post("/api/recruiter/jobs")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_A, "a@stripe.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.jobTitle").exists())
                .andExpect(jsonPath("$.fieldErrors.companyName").exists())
                .andExpect(jsonPath("$.fieldErrors.workMode").exists())
                .andExpect(jsonPath("$.fieldErrors.jobType").exists())
                .andExpect(jsonPath("$.fieldErrors.jobDescription").exists())
                .andExpect(jsonPath("$.fieldErrors.applicationDeadline").exists());
    }

    @Test
    void getMyJobs_returnsRecruiterScopedList() throws Exception {
        when(jobService.getRecruiterJobs(RECRUITER_A, "java", "PUBLISHED"))
                .thenReturn(List.of(sampleResponse(1L, JobStatus.PUBLISHED)));

        mockMvc.perform(get("/api/recruiter/jobs")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_A, "a@stripe.com"))
                        .param("search", "java")
                        .param("status", "PUBLISHED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].status").value("PUBLISHED"));
    }

    @Test
    void updateJob_whenOwnedByAnotherRecruiter_returns404() throws Exception {
        when(jobService.updateJob(eq(RECRUITER_B), eq(1L), any(JobRequest.class)))
                .thenThrow(new ResourceNotFoundException("Job posting not found with id: 1"));

        mockMvc.perform(put("/api/recruiter/jobs/1")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_B, "b@acme.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleRequest())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void deleteJob_returns204ForOwner() throws Exception {
        doNothing().when(jobService).deleteJob(RECRUITER_A, 1L);

        mockMvc.perform(delete("/api/recruiter/jobs/1")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_A, "a@stripe.com")))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteJob_whenNotOwned_returns404() throws Exception {
        doThrow(new ResourceNotFoundException("Job posting not found with id: 1"))
                .when(jobService).deleteJob(RECRUITER_B, 1L);

        mockMvc.perform(delete("/api/recruiter/jobs/1")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_B, "b@acme.com")))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteJob_whenApplicationsExist_returns409WithCloseAdvice() throws Exception {
        doThrow(new ResourceConflictException(
                "This job posting cannot be deleted because it has existing applications. Close the job posting instead."
        )).when(jobService).deleteJob(RECRUITER_A, 1L);

        mockMvc.perform(delete("/api/recruiter/jobs/1")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_A, "a@stripe.com")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(
                        "This job posting cannot be deleted because it has existing applications. Close the job posting instead."
                ));
    }

    @Test
    void publishJob_returnsOkWithPublishedStatus() throws Exception {
        when(jobService.publishJob(RECRUITER_A, 1L))
                .thenReturn(sampleResponse(1L, JobStatus.PUBLISHED));

        mockMvc.perform(patch("/api/recruiter/jobs/1/publish")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_A, "a@stripe.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }

    @Test
    void closeJob_returnsOkWithClosedStatus() throws Exception {
        when(jobService.closeJob(RECRUITER_A, 1L))
                .thenReturn(sampleResponse(1L, JobStatus.CLOSED));

        mockMvc.perform(patch("/api/recruiter/jobs/1/close")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_A, "a@stripe.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));
    }
}
