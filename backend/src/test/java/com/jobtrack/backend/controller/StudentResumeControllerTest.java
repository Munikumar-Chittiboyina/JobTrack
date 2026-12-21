package com.jobtrack.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jobtrack.backend.config.SecurityConfig;
import com.jobtrack.backend.dto.StudentResponse;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.security.JwtAuthenticationFilter;
import com.jobtrack.backend.security.JwtService;
import com.jobtrack.backend.security.RestAccessDeniedHandler;
import com.jobtrack.backend.security.RestAuthenticationEntryPoint;
import com.jobtrack.backend.service.ResumeService;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(StudentResumeController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class StudentResumeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private ResumeService resumeService;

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

    private StudentResponse withResume() {
        return new StudentResponse(
                1L,
                "Aarav Sharma",
                "aarav@example.com",
                LocalDateTime.of(2026, 12, 19, 19, 0),
                true,
                "Aarav_Resume.pdf",
                LocalDateTime.of(2026, 12, 19, 22, 5),
                null,
                null,
                null,
                null,
                null,
                List.of()
        );
    }

    @Test
    void uploadResume_withoutToken_returns401() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.US_ASCII)
        );
        mockMvc.perform(multipart("/api/student/resume").file(file))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void uploadResume_withRecruiterToken_returns403() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.US_ASCII)
        );
        mockMvc.perform(multipart("/api/student/resume")
                        .file(file)
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(2L, "r@stripe.com")))
                .andExpect(status().isForbidden());
    }

    @Test
    void uploadResume_withValidStudentToken_returnsSafeMetadata() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "Aarav_Resume.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.US_ASCII)
        );
        when(resumeService.uploadOrReplaceResume(eq(1L), any())).thenReturn(withResume());

        mockMvc.perform(multipart("/api/student/resume")
                        .file(file)
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(1L, "aarav@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasResume").value(true))
                .andExpect(jsonPath("$.resumeFileName").value("Aarav_Resume.pdf"))
                .andExpect(jsonPath("$.resumeStorageKey").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void downloadMyResume_returnsPdfWithSecurityHeaders() throws Exception {
        when(resumeService.getStudentResume(1L))
                .thenReturn(new ResumeService.ResumeDownload(
                        new ByteArrayResource("%PDF-1.4".getBytes(StandardCharsets.US_ASCII)),
                        "Aarav_Resume.pdf"
                ));

        mockMvc.perform(get("/api/student/resume")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(1L, "aarav@example.com"))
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
    void deleteMyResume_clearsResumeMetadata() throws Exception {
        StudentResponse cleared = new StudentResponse(
                1L, "Aarav Sharma", "aarav@example.com",
                LocalDateTime.of(2026, 12, 19, 19, 0),
                false, null, null,
                null, null, null, null, null, List.of()
        );
        when(resumeService.deleteStudentResume(1L)).thenReturn(cleared);

        mockMvc.perform(delete("/api/student/resume")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(1L, "aarav@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasResume").value(false))
                .andExpect(jsonPath("$.resumeFileName").doesNotExist());
    }

    @Test
    void getMyResume_whenPhysicalFileMissing_returns404WithoutPathLeak() throws Exception {
        when(resumeService.getStudentResume(1L))
                .thenThrow(new ResourceNotFoundException("Stored resume file could not be found"));

        mockMvc.perform(get("/api/student/resume")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(1L, "aarav@example.com")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Stored resume file could not be found"));
    }
}
