package com.jobtrack.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobtrack.backend.dto.LoginRequest;
import com.jobtrack.backend.dto.RecruiterAuthResponse;
import com.jobtrack.backend.dto.RecruiterRegistrationRequest;
import com.jobtrack.backend.dto.RecruiterResponse;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.UserRole;
import com.jobtrack.backend.exception.DuplicateEmailException;
import com.jobtrack.backend.exception.InvalidCredentialsException;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.repository.RecruiterRepository;
import com.jobtrack.backend.security.AuthenticatedUser;
import com.jobtrack.backend.security.JwtService;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class RecruiterAuthServiceTest {

    @Mock
    private RecruiterRepository recruiterRepository;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private RecruiterAuthService recruiterAuthService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        jwtService = new JwtService(
                new ObjectMapper(),
                "unit-test-recruiter-jwt-secret-key-32-bytes-long",
                60_000L
        );
        recruiterAuthService = new RecruiterAuthService(
                recruiterRepository,
                passwordEncoder,
                jwtService
        );
    }

    @Test
    void register_savesRecruiterWithBCryptHashAndNormalizesFields() {
        RecruiterRegistrationRequest request = new RecruiterRegistrationRequest(
                "  Priya Nair  ",
                "  Priya.Nair@Stripe.COM ",
                "SecureRecruit99",
                "  Stripe  ",
                "  Technical Recruiter  "
        );
        when(recruiterRepository.existsByEmailIgnoreCase("priya.nair@stripe.com"))
                .thenReturn(false);
        when(recruiterRepository.save(any(Recruiter.class))).thenAnswer(invocation -> {
            Recruiter recruiter = invocation.getArgument(0);
            recruiter.setId(9L);
            return recruiter;
        });

        RecruiterResponse response = recruiterAuthService.register(request);

        ArgumentCaptor<Recruiter> captor = ArgumentCaptor.forClass(Recruiter.class);
        verify(recruiterRepository).save(captor.capture());
        Recruiter saved = captor.getValue();

        assertThat(saved.getFullName()).isEqualTo("Priya Nair");
        assertThat(saved.getEmail()).isEqualTo("priya.nair@stripe.com");
        assertThat(saved.getCompanyName()).isEqualTo("Stripe");
        assertThat(saved.getDesignation()).isEqualTo("Technical Recruiter");
        assertThat(saved.getPassword()).startsWith("$2");
        assertThat(passwordEncoder.matches("SecureRecruit99", saved.getPassword())).isTrue();

        assertThat(response.id()).isEqualTo(9L);
        assertThat(response.companyName()).isEqualTo("Stripe");
    }

    @Test
    void register_whenEmailExists_throwsDuplicateEmailException() {
        RecruiterRegistrationRequest request = new RecruiterRegistrationRequest(
                "Priya Nair",
                "priya@stripe.com",
                "SecureRecruit99",
                "Stripe",
                "Technical Recruiter"
        );
        when(recruiterRepository.existsByEmailIgnoreCase("priya@stripe.com")).thenReturn(true);

        assertThatThrownBy(() -> recruiterAuthService.register(request))
                .isInstanceOf(DuplicateEmailException.class);
        verify(recruiterRepository, never()).save(any(Recruiter.class));
    }

    @Test
    void login_withValidCredentials_returnsRecruiterRoleJwtAndSafeResponse() {
        Recruiter recruiter = new Recruiter();
        recruiter.setId(9L);
        recruiter.setFullName("Priya Nair");
        recruiter.setEmail("priya@stripe.com");
        recruiter.setCompanyName("Stripe");
        recruiter.setDesignation("Technical Recruiter");
        recruiter.setPassword(passwordEncoder.encode("SecureRecruit99"));

        when(recruiterRepository.findByEmailIgnoreCase("priya@stripe.com"))
                .thenReturn(Optional.of(recruiter));

        RecruiterAuthResponse response = recruiterAuthService.login(
                new LoginRequest("  PRIYA@stripe.com ", "SecureRecruit99")
        );

        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.role()).isEqualTo(UserRole.RECRUITER);
        assertThat(response.recruiter().id()).isEqualTo(9L);
        assertThat(response.recruiter().companyName()).isEqualTo("Stripe");

        Optional<AuthenticatedUser> parsed = jwtService.parseAuthenticatedUser(response.token());
        assertThat(parsed).contains(new AuthenticatedUser(9L, "priya@stripe.com", UserRole.RECRUITER));
    }

    @Test
    void login_withUnknownEmail_throwsInvalidCredentials() {
        when(recruiterRepository.findByEmailIgnoreCase("unknown@stripe.com"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> recruiterAuthService.login(
                new LoginRequest("unknown@stripe.com", "SecureRecruit99")
        )).isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void login_withWrongPassword_throwsInvalidCredentials() {
        Recruiter recruiter = new Recruiter();
        recruiter.setId(9L);
        recruiter.setEmail("priya@stripe.com");
        recruiter.setPassword(passwordEncoder.encode("CorrectPass99"));

        when(recruiterRepository.findByEmailIgnoreCase("priya@stripe.com"))
                .thenReturn(Optional.of(recruiter));

        assertThatThrownBy(() -> recruiterAuthService.login(
                new LoginRequest("priya@stripe.com", "WrongPass99")
        )).isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void getCurrentRecruiter_whenMissing_throwsNotFound() {
        when(recruiterRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> recruiterAuthService.getCurrentRecruiter(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
