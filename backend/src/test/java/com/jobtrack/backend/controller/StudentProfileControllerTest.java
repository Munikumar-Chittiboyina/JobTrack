package com.jobtrack.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jobtrack.backend.config.SecurityConfig;
import com.jobtrack.backend.dto.StudentProfileUpdateRequest;
import com.jobtrack.backend.dto.StudentResponse;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.exception.DuplicateEmailException;
import com.jobtrack.backend.security.JwtAuthenticationFilter;
import com.jobtrack.backend.security.JwtService;
import com.jobtrack.backend.security.RestAccessDeniedHandler;
import com.jobtrack.backend.security.RestAuthenticationEntryPoint;
import com.jobtrack.backend.service.StudentProfileService;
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

@WebMvcTest(StudentProfileController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class StudentProfileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private StudentProfileService studentProfileService;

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

    private StudentResponse sampleProfile(Long id, String name, String email, String role, List<String> skills) {
        return new StudentResponse(
                id,
                name,
                email,
                LocalDateTime.of(2026, 12, 20, 10, 0),
                false,
                null,
                null,
                role,
                role,
                "Hyderabad",
                "Immediate",
                "Profile summary for " + name,
                skills
        );
    }

    @Test
    void getMyProfile_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/student/profile"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getMyProfile_withRecruiterToken_returns403() throws Exception {
        mockMvc.perform(get("/api/student/profile")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(10L, "recruiter@example.com")))
                .andExpect(status().isForbidden());
    }

    @Test
    void getMyProfile_returnsOnlyAuthenticatedStudentsProfile() throws Exception {
        when(studentProfileService.getProfile(1L))
                .thenReturn(sampleProfile(1L, "Sravani", "sravani@example.com", "Java Developer", List.of("Java")));
        when(studentProfileService.getProfile(2L))
                .thenReturn(sampleProfile(2L, "Munikumar", "munikumar@example.com", "React Developer", List.of("React")));

        mockMvc.perform(get("/api/student/profile")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(1L, "sravani@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.fullName").value("Sravani"))
                .andExpect(jsonPath("$.targetRole").value("Java Developer"))
                .andExpect(jsonPath("$.skills[0]").value("Java"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.resumeStorageKey").doesNotExist());

        mockMvc.perform(get("/api/student/profile")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(2L, "munikumar@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(2))
                .andExpect(jsonPath("$.fullName").value("Munikumar"))
                .andExpect(jsonPath("$.targetRole").value("React Developer"))
                .andExpect(jsonPath("$.skills[0]").value("React"));
    }

    @Test
    void updateMyProfile_ignoresForgedStudentIdInBodyAndUpdatesOnlyAuthenticatedUser() throws Exception {
        when(studentProfileService.updateProfile(eq(1L), any(StudentProfileUpdateRequest.class)))
                .thenReturn(sampleProfile(1L, "Sravani", "sravani@example.com", "Backend Engineer", List.of("Spring Boot")));

        String bodyWithForgedId = """
                {
                  "id": 999,
                  "studentId": 999,
                  "fullName": "Sravani",
                  "email": "sravani@example.com",
                  "title": "Backend Engineer",
                  "targetRole": "Backend Engineer",
                  "preferredLocation": "Hyderabad",
                  "availability": "Immediate",
                  "bio": "Updated bio",
                  "skills": ["Spring Boot"]
                }
                """;

        mockMvc.perform(put("/api/student/profile")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(1L, "sravani@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyWithForgedId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.targetRole").value("Backend Engineer"));

        verify(studentProfileService).updateProfile(eq(1L), any(StudentProfileUpdateRequest.class));
    }

    @Test
    void updateMyProfile_withInvalidPayload_returns400() throws Exception {
        mockMvc.perform(put("/api/student/profile")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(1L, "sravani@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"\",\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.fullName").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
    }

    @Test
    void updateMyProfile_withDuplicateEmail_returns409() throws Exception {
        when(studentProfileService.updateProfile(eq(1L), any(StudentProfileUpdateRequest.class)))
                .thenThrow(new DuplicateEmailException("Another student account already uses email 'taken@example.com'"));

        mockMvc.perform(put("/api/student/profile")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(1L, "sravani@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Sravani\",\"email\":\"taken@example.com\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void updateMyProfile_withoutToken_returns401_andRecruiterReturns403() throws Exception {
        String validBody = "{\"fullName\":\"Sravani\",\"email\":\"sravani@example.com\"}";

        mockMvc.perform(put("/api/student/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/student/profile")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(2L, "r@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isForbidden());
    }
}
