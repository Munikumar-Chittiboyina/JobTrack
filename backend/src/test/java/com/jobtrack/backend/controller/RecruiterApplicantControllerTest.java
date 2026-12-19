package com.jobtrack.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobtrack.backend.config.SecurityConfig;
import com.jobtrack.backend.dto.ApplicantResponse;
import com.jobtrack.backend.dto.UpdateApplicantStatusRequest;
import com.jobtrack.backend.entity.ApplicationStatus;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.entity.WorkMode;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.security.JwtAuthenticationFilter;
import com.jobtrack.backend.security.JwtService;
import com.jobtrack.backend.security.RestAccessDeniedHandler;
import com.jobtrack.backend.security.RestAuthenticationEntryPoint;
import com.jobtrack.backend.service.RecruiterApplicantService;
import com.jobtrack.backend.service.ResumeService;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(RecruiterApplicantController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class RecruiterApplicantControllerTest {

    private static final Long RECRUITER_A = 1L;
    private static final Long RECRUITER_B = 2L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private RecruiterApplicantService applicantService;

    @MockitoBean
    private ResumeService resumeService;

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

    private ApplicantResponse sampleApplicant(Long appId, Long jobId, ApplicationStatus status) {
        return new ApplicantResponse(
                appId,
                jobId,
                "Backend Engineer",
                "Stripe",
                "Bengaluru",
                WorkMode.HYBRID,
                10L,
                "Aarav Sharma",
                "aarav@example.com",
                "Aarav_Resume.pdf",
                "/api/recruiter/applicants/" + appId + "/resume",
                status,
                LocalDate.of(2026, 12, 19),
                "₹22L – ₹30L",
                "Applied through JobTrack Browse Jobs.",
                LocalDateTime.of(2026, 12, 19, 21, 50),
                LocalDateTime.of(2026, 12, 19, 21, 50)
        );
    }

    @Test
    void getAllApplicants_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/recruiter/applicants"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void getAllApplicants_withStudentToken_returns403Forbidden() throws Exception {
        mockMvc.perform(get("/api/recruiter/applicants")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(10L, "s@example.com")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void getAllApplicants_withRecruiterToken_returnsListWithoutPassword() throws Exception {
        when(applicantService.getApplicants(RECRUITER_A, null, "aarav", "APPLIED", null, null, null))
                .thenReturn(List.of(sampleApplicant(100L, 5L, ApplicationStatus.APPLIED)));

        mockMvc.perform(get("/api/recruiter/applicants")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_A, "a@stripe.com"))
                        .param("search", "aarav")
                        .param("status", "APPLIED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(100))
                .andExpect(jsonPath("$[0].studentName").value("Aarav Sharma"))
                .andExpect(jsonPath("$[0].studentEmail").value("aarav@example.com"))
                .andExpect(jsonPath("$[0].resumeFileName").value("Aarav_Resume.pdf"))
                .andExpect(jsonPath("$[0].password").doesNotExist());
    }

    @Test
    void getAllApplicants_withCombinedAdvancedFilters_returnsFilteredList() throws Exception {
        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 31);
        when(applicantService.getApplicants(
                RECRUITER_A, 5L, "backend", "SHORTLISTED", true, from, to
        )).thenReturn(List.of(sampleApplicant(101L, 5L, ApplicationStatus.SHORTLISTED)));

        mockMvc.perform(get("/api/recruiter/applicants")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_A, "a@stripe.com"))
                        .param("jobId", "5")
                        .param("search", "backend")
                        .param("status", "SHORTLISTED")
                        .param("hasResume", "true")
                        .param("appliedFrom", "2026-12-01")
                        .param("appliedTo", "2026-12-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(101))
                .andExpect(jsonPath("$[0].status").value("SHORTLISTED"));
    }

    @Test
    void getAllApplicants_withInvalidDateOrBooleanFilter_returns400() throws Exception {
        mockMvc.perform(get("/api/recruiter/applicants")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_A, "a@stripe.com"))
                        .param("appliedFrom", "not-a-date"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/recruiter/applicants")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_A, "a@stripe.com"))
                        .param("hasResume", "invalid"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getAllApplicants_withNoMatches_returnsEmptyArray() throws Exception {
        when(applicantService.getApplicants(RECRUITER_A, null, "nobody@example.com", "REJECTED", null, null, null))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/recruiter/applicants")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_A, "a@stripe.com"))
                        .param("search", "nobody@example.com")
                        .param("status", "REJECTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void getApplicantsForJob_whenOwnedByAnotherRecruiter_returns404() throws Exception {
        when(applicantService.getApplicants(RECRUITER_B, 5L, null, null, null, null, null))
                .thenThrow(new ResourceNotFoundException("Job posting not found with id: 5"));

        mockMvc.perform(get("/api/recruiter/jobs/5/applicants")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_B, "b@acme.com")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void getApplicantById_withValidOwner_returns200() throws Exception {
        when(applicantService.getApplicantById(RECRUITER_A, 100L))
                .thenReturn(sampleApplicant(100L, 5L, ApplicationStatus.SHORTLISTED));

        mockMvc.perform(get("/api/recruiter/applicants/100")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_A, "a@stripe.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.status").value("SHORTLISTED"));
    }

    @Test
    void getApplicantResume_withValidOwner_returnsPdfWithNosniff() throws Exception {
        byte[] pdfBytes = "%PDF-1.4\n%resume".getBytes(StandardCharsets.US_ASCII);
        when(resumeService.getApplicantResumeForRecruiter(RECRUITER_A, 100L))
                .thenReturn(new ResumeService.ResumeDownload(
                        new ByteArrayResource(pdfBytes),
                        "Aarav_Resume.pdf"
                ));

        mockMvc.perform(get("/api/recruiter/applicants/100/resume")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_A, "a@stripe.com"))
                        .param("download", "true"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"Aarav_Resume.pdf\""
                ));
    }

    @Test
    void getApplicantResume_withStudentToken_returns403() throws Exception {
        mockMvc.perform(get("/api/recruiter/applicants/100/resume")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(10L, "s@example.com")))
                .andExpect(status().isForbidden());
    }

    @Test
    void getApplicantResume_whenNotOwned_returns404() throws Exception {
        when(resumeService.getApplicantResumeForRecruiter(RECRUITER_B, 100L))
                .thenThrow(new ResourceNotFoundException("Applicant application not found with id: 100"));

        mockMvc.perform(get("/api/recruiter/applicants/100/resume")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_B, "b@acme.com")))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateApplicantStatus_withValidRecruiter_returns200() throws Exception {
        when(applicantService.updateApplicantStatus(
                eq(RECRUITER_A),
                eq(100L),
                any(UpdateApplicantStatusRequest.class)
        )).thenReturn(sampleApplicant(100L, 5L, ApplicationStatus.INTERVIEW));

        mockMvc.perform(patch("/api/recruiter/applicants/100/status")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_A, "a@stripe.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpdateApplicantStatusRequest(ApplicationStatus.INTERVIEW)
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INTERVIEW"));
    }

    @Test
    void updateApplicantStatus_withStudentToken_returns403Forbidden() throws Exception {
        mockMvc.perform(patch("/api/recruiter/applicants/100/status")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(10L, "s@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SHORTLISTED\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void updateApplicantStatus_withMissingStatus_returns400() throws Exception {
        mockMvc.perform(patch("/api/recruiter/applicants/100/status")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(RECRUITER_A, "a@stripe.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.status").exists());
    }
}
