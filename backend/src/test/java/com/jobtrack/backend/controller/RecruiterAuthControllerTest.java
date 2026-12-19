package com.jobtrack.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobtrack.backend.config.SecurityConfig;
import com.jobtrack.backend.dto.ForgotPasswordRequest;
import com.jobtrack.backend.dto.LoginRequest;
import com.jobtrack.backend.dto.MessageResponse;
import com.jobtrack.backend.dto.RecruiterAuthResponse;
import com.jobtrack.backend.dto.RecruiterRegistrationRequest;
import com.jobtrack.backend.dto.RecruiterResponse;
import com.jobtrack.backend.dto.ResetPasswordRequest;
import com.jobtrack.backend.dto.ResetTokenValidationResponse;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.entity.UserRole;
import com.jobtrack.backend.exception.DuplicateEmailException;
import com.jobtrack.backend.exception.InvalidCredentialsException;
import com.jobtrack.backend.security.JwtAuthenticationFilter;
import com.jobtrack.backend.security.JwtService;
import com.jobtrack.backend.security.RestAccessDeniedHandler;
import com.jobtrack.backend.security.RestAuthenticationEntryPoint;
import com.jobtrack.backend.service.PasswordResetService;
import com.jobtrack.backend.service.RecruiterAuthService;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(RecruiterAuthController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class RecruiterAuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private RecruiterAuthService recruiterAuthService;

    @MockitoBean
    private PasswordResetService passwordResetService;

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

    private RecruiterResponse sampleResponse(Long id) {
        return new RecruiterResponse(
                id,
                "Priya Nair",
                "priya@stripe.com",
                "Stripe",
                "Technical Recruiter",
                LocalDateTime.of(2026, 12, 19, 20, 10)
        );
    }

    @Test
    void register_withValidRequest_returns201WithoutPassword() throws Exception {
        RecruiterRegistrationRequest request = new RecruiterRegistrationRequest(
                "Priya Nair",
                "priya@stripe.com",
                "StrongPass123",
                "Stripe",
                "Technical Recruiter"
        );
        when(recruiterAuthService.register(any(RecruiterRegistrationRequest.class)))
                .thenReturn(sampleResponse(5L));

        mockMvc.perform(post("/api/recruiter/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.fullName").value("Priya Nair"))
                .andExpect(jsonPath("$.email").value("priya@stripe.com"))
                .andExpect(jsonPath("$.companyName").value("Stripe"))
                .andExpect(jsonPath("$.designation").value("Technical Recruiter"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void register_withDuplicateEmail_returns409Conflict() throws Exception {
        RecruiterRegistrationRequest request = new RecruiterRegistrationRequest(
                "Priya Nair",
                "priya@stripe.com",
                "StrongPass123",
                "Stripe",
                "Technical Recruiter"
        );
        when(recruiterAuthService.register(any(RecruiterRegistrationRequest.class)))
                .thenThrow(new DuplicateEmailException(
                        "A recruiter account with email 'priya@stripe.com' already exists"
                ));

        mockMvc.perform(post("/api/recruiter/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"));
    }

    @Test
    void register_withInvalidPayload_returns400WithFieldErrors() throws Exception {
        RecruiterRegistrationRequest invalid = new RecruiterRegistrationRequest(
                "", "bad-email", "short", "", ""
        );

        mockMvc.perform(post("/api/recruiter/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.fullName").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists())
                .andExpect(jsonPath("$.fieldErrors.companyName").exists())
                .andExpect(jsonPath("$.fieldErrors.designation").exists());
    }

    @Test
    void login_withValidCredentials_returns200WithRecruiterJwt() throws Exception {
        LoginRequest request = new LoginRequest("priya@stripe.com", "StrongPass123");
        RecruiterAuthResponse response = RecruiterAuthResponse.of(
                "recruiter.jwt.token",
                86_400_000L,
                sampleResponse(5L)
        );
        when(recruiterAuthService.login(any(LoginRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/recruiter/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("recruiter.jwt.token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.role").value("RECRUITER"))
                .andExpect(jsonPath("$.recruiter.id").value(5))
                .andExpect(jsonPath("$.recruiter.companyName").value("Stripe"))
                .andExpect(jsonPath("$.recruiter.password").doesNotExist());
    }

    @Test
    void login_withInvalidCredentials_returns401() throws Exception {
        LoginRequest request = new LoginRequest("priya@stripe.com", "WrongPass");
        when(recruiterAuthService.login(any(LoginRequest.class)))
                .thenThrow(new InvalidCredentialsException("Invalid email or password"));

        mockMvc.perform(post("/api/recruiter/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void me_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/recruiter/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void me_withStudentToken_returns403Forbidden() throws Exception {
        mockMvc.perform(get("/api/recruiter/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, studentBearer(1L, "student@example.com")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void me_withRecruiterToken_returns200() throws Exception {
        when(recruiterAuthService.getCurrentRecruiter(5L)).thenReturn(sampleResponse(5L));

        mockMvc.perform(get("/api/recruiter/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, recruiterBearer(5L, "priya@stripe.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.email").value("priya@stripe.com"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void recruiterForgotPassword_withoutAuth_returnsGeneric200() throws Exception {
        when(passwordResetService.requestPasswordReset("priya@stripe.com", UserRole.RECRUITER))
                .thenReturn(new MessageResponse(PasswordResetService.GENERIC_REQUEST_MESSAGE));

        mockMvc.perform(post("/api/recruiter/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ForgotPasswordRequest("priya@stripe.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(PasswordResetService.GENERIC_REQUEST_MESSAGE))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void recruiterValidateResetToken_andResetPassword_returnExpectedResponses() throws Exception {
        when(passwordResetService.validateResetToken("rec-token", UserRole.RECRUITER))
                .thenReturn(new ResetTokenValidationResponse(true, PasswordResetService.VALID_TOKEN_MESSAGE));
        when(passwordResetService.validateResetToken("student-token", UserRole.RECRUITER))
                .thenReturn(new ResetTokenValidationResponse(false, PasswordResetService.INVALID_TOKEN_MESSAGE));

        mockMvc.perform(get("/api/recruiter/auth/reset-password/validate").param("token", "rec-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true));

        mockMvc.perform(get("/api/recruiter/auth/reset-password/validate").param("token", "student-token"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.valid").value(false));

        ResetPasswordRequest request = new ResetPasswordRequest("rec-token", "NewRecruit1!", "NewRecruit1!");
        when(passwordResetService.resetPassword(request, UserRole.RECRUITER))
                .thenReturn(new MessageResponse(PasswordResetService.RESET_SUCCESS_MESSAGE));

        mockMvc.perform(post("/api/recruiter/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(PasswordResetService.RESET_SUCCESS_MESSAGE))
                .andExpect(jsonPath("$.token").doesNotExist());
    }
}
