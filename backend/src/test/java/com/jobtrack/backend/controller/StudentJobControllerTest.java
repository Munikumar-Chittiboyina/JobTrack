package com.jobtrack.backend.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jobtrack.backend.config.SecurityConfig;
import com.jobtrack.backend.dto.JobApplicationResponse;
import com.jobtrack.backend.dto.JobResponse;
import com.jobtrack.backend.dto.RecommendedJobResponse;
import com.jobtrack.backend.entity.ApplicationStatus;
import com.jobtrack.backend.entity.JobStatus;
import com.jobtrack.backend.entity.JobType;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.entity.WorkMode;
import com.jobtrack.backend.exception.DuplicateApplicationException;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.security.JwtAuthenticationFilter;
import com.jobtrack.backend.security.JwtService;
import com.jobtrack.backend.security.RestAccessDeniedHandler;
import com.jobtrack.backend.security.RestAuthenticationEntryPoint;
import com.jobtrack.backend.service.JobApplicationService;
import com.jobtrack.backend.service.JobRecommendationService;
import com.jobtrack.backend.service.JobService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(StudentJobController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class StudentJobControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private JobService jobService;

    @MockitoBean
    private JobApplicationService jobApplicationService;

    @MockitoBean
    private JobRecommendationService jobRecommendationService;

    private String studentBearer(Long id, String email) {
        Student student = new Student();
        student.setId(id);
        student.setEmail(email);
        return "Bearer " + jwtService.generateToken(student);
    }

    private String recruiterBearer(Long id, String email) {
        Recruiter recruiter = new Recruiter();
        recruiter.setId(id);
        recruiter.setEmail(email);
        return "Bearer " + jwtService.generateRecruiterToken(recruiter);
    }

    private JobResponse publishedJob(Long id) {
        return new JobResponse(
                id,
                "Full Stack Intern",
                "Stripe",
                "Remote",
                WorkMode.REMOTE,
                JobType.INTERNSHIP,
                "0-1 years",
                "₹50k/month",
                "Work on React and Spring Boot.",
                "React, Java, MySQL",
                LocalDate.now().plusDays(20),
                JobStatus.PUBLISHED,
                LocalDateTime.of(2026, 12, 19, 21, 0),
                LocalDateTime.of(2026, 12, 19, 21, 0),
                1L,
                "Priya Nair",
                "Technical Recruiter"
        );
    }

    private JobApplicationResponse appliedResponse(Long appId, Long jobId) {
        return new JobApplicationResponse(
                appId,
                jobId,
                "Stripe",
                "Full Stack Intern",
                "Remote",
                WorkMode.REMOTE,
                ApplicationStatus.APPLIED,
                LocalDate.of(2026, 12, 19),
                "₹50k/month",
                null,
                "Applied through JobTrack Browse Jobs.",
                LocalDateTime.of(2026, 12, 19, 21, 45),
                LocalDateTime.of(2026, 12, 19, 21, 45)
        );
    }

    @Test
    void getPublishedJobs_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/jobs"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void getPublishedJobs_withRecruiterToken_returns403Forbidden() throws Exception {
        mockMvc.perform(get("/api/jobs")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(1L, "r@stripe.com")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void getPublishedJobs_withStudentToken_returnsPublishedList() throws Exception {
        when(jobService.getPublishedJobs("react", "INTERNSHIP", "REMOTE"))
                .thenReturn(List.of(publishedJob(3L)));

        mockMvc.perform(get("/api/jobs")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(1L, "s@example.com"))
                        .param("search", "react")
                        .param("jobType", "INTERNSHIP")
                        .param("workMode", "REMOTE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(3))
                .andExpect(jsonPath("$[0].status").value("PUBLISHED"))
                .andExpect(jsonPath("$[0].jobType").value("INTERNSHIP"));
    }

    @Test
    void getPublishedJobById_whenNotPublished_returns404() throws Exception {
        when(jobService.getPublishedJobById(99L))
                .thenThrow(new ResourceNotFoundException("Published job not found with id: 99"));

        mockMvc.perform(get("/api/jobs/99")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(1L, "s@example.com")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void applyToJob_withoutToken_returns401() throws Exception {
        mockMvc.perform(post("/api/jobs/3/apply"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void applyToJob_withRecruiterToken_returns403Forbidden() throws Exception {
        mockMvc.perform(post("/api/jobs/3/apply")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(1L, "r@stripe.com")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void applyToJob_withValidStudentToken_returns201AndLocationHeader() throws Exception {
        when(jobApplicationService.applyToJob(1L, 3L)).thenReturn(appliedResponse(55L, 3L));

        mockMvc.perform(post("/api/jobs/3/apply")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(1L, "s@example.com")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/applications/55"))
                .andExpect(jsonPath("$.id").value(55))
                .andExpect(jsonPath("$.jobId").value(3))
                .andExpect(jsonPath("$.status").value("APPLIED"))
                .andExpect(jsonPath("$.companyName").value("Stripe"));
    }

    @Test
    void applyToJob_whenDuplicate_returns409Conflict() throws Exception {
        when(jobApplicationService.applyToJob(1L, 3L))
                .thenThrow(new DuplicateApplicationException("You have already applied to this job"));

        mockMvc.perform(post("/api/jobs/3/apply")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(1L, "s@example.com")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("You have already applied to this job"));
    }

    @Test
    void applyToJob_whenDraftOrClosed_returns400BadRequest() throws Exception {
        when(jobApplicationService.applyToJob(1L, 4L))
                .thenThrow(new IllegalArgumentException(
                        "This job posting is not currently accepting applications"
                ));

        mockMvc.perform(post("/api/jobs/4/apply")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(1L, "s@example.com")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void applyToJob_whenMissing_returns404NotFound() throws Exception {
        when(jobApplicationService.applyToJob(1L, 404L))
                .thenThrow(new ResourceNotFoundException("Job posting not found with id: 404"));

        mockMvc.perform(post("/api/jobs/404/apply")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(1L, "s@example.com")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void getRecommendedJobs_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/jobs/recommended"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void getRecommendedJobs_withRecruiterToken_returns403Forbidden() throws Exception {
        mockMvc.perform(get("/api/jobs/recommended")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(1L, "r@stripe.com")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void getRecommendedJobs_withStudentToken_usesAuthenticatedStudentId() throws Exception {
        RecommendedJobResponse recommendation = new RecommendedJobResponse(
                publishedJob(3L),
                85,
                List.of("React", "Java"),
                true,
                true,
                List.of("Matches 2 skills: React, Java", "Matches preferred location: Remote")
        );
        when(jobRecommendationService.getRecommendedJobs(42L))
                .thenReturn(List.of(recommendation));

        mockMvc.perform(get("/api/jobs/recommended")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(42L, "sravani@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].job.id").value(3))
                .andExpect(jsonPath("$[0].matchScore").value(85))
                .andExpect(jsonPath("$[0].matchedSkills[0]").value("React"))
                .andExpect(jsonPath("$[0].roleMatch").value(true))
                .andExpect(jsonPath("$[0].locationMatch").value(true));
    }
}
