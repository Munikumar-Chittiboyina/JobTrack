package com.jobtrack.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobtrack.backend.config.SecurityConfig;
import com.jobtrack.backend.dto.AuthResponse;
import com.jobtrack.backend.dto.ForgotPasswordRequest;
import com.jobtrack.backend.dto.LoginRequest;
import com.jobtrack.backend.dto.MessageResponse;
import com.jobtrack.backend.dto.RegistrationRequest;
import com.jobtrack.backend.dto.ResetPasswordRequest;
import com.jobtrack.backend.dto.ResetTokenValidationResponse;
import com.jobtrack.backend.dto.StudentResponse;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.entity.UserRole;
import com.jobtrack.backend.exception.DuplicateEmailException;
import com.jobtrack.backend.exception.InvalidCredentialsException;
import com.jobtrack.backend.security.JwtAuthenticationFilter;
import com.jobtrack.backend.security.JwtService;
import com.jobtrack.backend.security.RestAccessDeniedHandler;
import com.jobtrack.backend.security.RestAuthenticationEntryPoint;
import com.jobtrack.backend.service.PasswordResetService;
import com.jobtrack.backend.service.StudentAuthService;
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

@WebMvcTest(AuthController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private StudentAuthService studentAuthService;

    @MockitoBean
    private PasswordResetService passwordResetService;

    private String bearerToken(Long id, String email) {
        Student student = new Student();
        student.setId(id);
        student.setEmail(email);
        return "Bearer " + jwtService.generateToken(student);
    }

    @Test
    void register_withValidRequest_returns201WithoutPassword() throws Exception {
        RegistrationRequest request = new RegistrationRequest(
                "Aarav Sharma",
                "aarav@example.com",
                "StrongPass123"
        );
        StudentResponse response = new StudentResponse(
                1L,
                "Aarav Sharma",
                "aarav@example.com",
                LocalDateTime.of(2026, 12, 19, 19, 5),
                false,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of()
        );
        when(studentAuthService.register(any(RegistrationRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.fullName").value("Aarav Sharma"))
                .andExpect(jsonPath("$.email").value("aarav@example.com"))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void register_withDuplicateEmail_returns409Conflict() throws Exception {
        RegistrationRequest request = new RegistrationRequest(
                "Aarav Sharma",
                "aarav@example.com",
                "StrongPass123"
        );
        when(studentAuthService.register(any(RegistrationRequest.class)))
                .thenThrow(new DuplicateEmailException(
                        "A student account with email 'aarav@example.com' already exists"
                ));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"));
    }

    @Test
    void register_withInvalidPayload_returns400WithFieldErrors() throws Exception {
        RegistrationRequest invalid = new RegistrationRequest("", "not-an-email", "short");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.fullName").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void login_withValidCredentials_returns200WithJwtAndSafeStudent() throws Exception {
        LoginRequest request = new LoginRequest("aarav@example.com", "StrongPass123");
        StudentResponse student = new StudentResponse(
                1L,
                "Aarav Sharma",
                "aarav@example.com",
                LocalDateTime.of(2026, 12, 19, 19, 5),
                false,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of()
        );
        AuthResponse authResponse = AuthResponse.of("sample.jwt.token", 86_400_000L, student);
        when(studentAuthService.login(any(LoginRequest.class))).thenReturn(authResponse);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("sample.jwt.token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(86_400_000L))
                .andExpect(jsonPath("$.student.id").value(1))
                .andExpect(jsonPath("$.student.fullName").value("Aarav Sharma"))
                .andExpect(jsonPath("$.student.email").value("aarav@example.com"))
                .andExpect(jsonPath("$.student.password").doesNotExist());
    }

    @Test
    void login_withInvalidCredentials_returns401Unauthorized() throws Exception {
        LoginRequest request = new LoginRequest("aarav@example.com", "WrongPass123");
        when(studentAuthService.login(any(LoginRequest.class)))
                .thenThrow(new InvalidCredentialsException("Invalid email or password"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void login_withInvalidPayload_returns400WithFieldErrors() throws Exception {
        LoginRequest invalid = new LoginRequest("bad-email", "");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void me_withoutToken_returns401Unauthorized() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void me_withValidToken_returnsAuthenticatedStudent() throws Exception {
        StudentResponse student = new StudentResponse(
                7L,
                "Aarav Sharma",
                "aarav@example.com",
                LocalDateTime.of(2026, 12, 19, 19, 5),
                false,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of()
        );
        when(studentAuthService.getCurrentStudent(7L)).thenReturn(student);

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(7L, "aarav@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.email").value("aarav@example.com"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void forgotPassword_withoutAuth_returnsGeneric200() throws Exception {
        when(passwordResetService.requestPasswordReset("unknown@example.com", UserRole.STUDENT))
                .thenReturn(new MessageResponse(PasswordResetService.GENERIC_REQUEST_MESSAGE));

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ForgotPasswordRequest("unknown@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(PasswordResetService.GENERIC_REQUEST_MESSAGE))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void validateResetToken_returns200WhenValidAnd400WhenInvalid() throws Exception {
        when(passwordResetService.validateResetToken("good-token", UserRole.STUDENT))
                .thenReturn(new ResetTokenValidationResponse(true, PasswordResetService.VALID_TOKEN_MESSAGE));
        when(passwordResetService.validateResetToken("bad-token", UserRole.STUDENT))
                .thenReturn(new ResetTokenValidationResponse(false, PasswordResetService.INVALID_TOKEN_MESSAGE));

        mockMvc.perform(get("/api/auth/reset-password/validate").param("token", "good-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true));

        mockMvc.perform(get("/api/auth/reset-password/validate").param("token", "bad-token"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.valid").value(false));
    }

    @Test
    void resetPassword_withoutAuth_returns200WithNoJwtToken() throws Exception {
        ResetPasswordRequest request = new ResetPasswordRequest("good-token", "NewPass123!", "NewPass123!");
        when(passwordResetService.resetPassword(request, UserRole.STUDENT))
                .thenReturn(new MessageResponse(PasswordResetService.RESET_SUCCESS_MESSAGE));

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(PasswordResetService.RESET_SUCCESS_MESSAGE))
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
    }
}
