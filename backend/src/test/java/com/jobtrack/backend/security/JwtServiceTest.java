package com.jobtrack.backend.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.entity.UserRole;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String TEST_SECRET = "test-secret-key-at-least-32-bytes-long-123456";
    private final ObjectMapper objectMapper = new ObjectMapper();

    private Student sampleStudent(Long id, String email) {
        Student student = new Student();
        student.setId(id);
        student.setEmail(email);
        student.setFullName("Aarav Sharma");
        return student;
    }

    @Test
    void generateAndValidateToken_roundTripsStudentClaims() {
        JwtService jwtService = new JwtService(objectMapper, TEST_SECRET, 60_000L);
        String token = jwtService.generateToken(sampleStudent(42L, "aarav@example.com"));

        Optional<AuthenticatedStudent> parsed = jwtService.parseAndValidateToken(token);

        assertThat(parsed).isPresent();
        assertThat(parsed.get().id()).isEqualTo(42L);
        assertThat(parsed.get().email()).isEqualTo("aarav@example.com");
    }

    @Test
    void parseAndValidateToken_whenExpired_returnsEmpty() {
        JwtService expiredJwtService = new JwtService(objectMapper, TEST_SECRET, -5_000L);
        String expiredToken = expiredJwtService.generateToken(sampleStudent(1L, "a@example.com"));

        assertThat(expiredJwtService.parseAndValidateToken(expiredToken)).isEmpty();
    }

    @Test
    void parseAndValidateToken_whenTamperedOrWrongKey_returnsEmpty() {
        JwtService issuer = new JwtService(objectMapper, TEST_SECRET, 60_000L);
        JwtService otherKey = new JwtService(
                objectMapper,
                "another-different-secret-key-32-bytes-long-999",
                60_000L
        );

        String token = issuer.generateToken(sampleStudent(1L, "a@example.com"));
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertThat(issuer.parseAndValidateToken(tampered)).isEmpty();
        assertThat(otherKey.parseAndValidateToken(token)).isEmpty();
    }

    @Test
    void parseAndValidateToken_rejectsAlgNoneDowngradeAndMalformed() {
        JwtService jwtService = new JwtService(objectMapper, TEST_SECRET, 60_000L);
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"1\",\"email\":\"a@b.com\",\"exp\":9999999999}".getBytes(StandardCharsets.UTF_8));
        String unsigned = header + "." + payload + ".";

        assertThat(jwtService.parseAndValidateToken(unsigned)).isEmpty();
        assertThat(jwtService.parseAndValidateToken("not-a-jwt")).isEmpty();
        assertThat(jwtService.parseAndValidateToken("")).isEmpty();
        assertThat(jwtService.parseAndValidateToken(null)).isEmpty();
    }

    @Test
    void constructor_withTooShortSecret_throwsIllegalStateException() {
        assertThatThrownBy(() -> new JwtService(objectMapper, "too-short", 60_000L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }

    @Test
    void recruiterToken_carriesRecruiterRoleAndIsNotAcceptedAsStudentToken() {
        JwtService jwtService = new JwtService(objectMapper, TEST_SECRET, 60_000L);
        Recruiter recruiter = new Recruiter();
        recruiter.setId(99L);
        recruiter.setEmail("recruiter@stripe.com");

        String token = jwtService.generateRecruiterToken(recruiter);

        assertThat(jwtService.parseAuthenticatedUser(token))
                .contains(new AuthenticatedUser(99L, "recruiter@stripe.com", UserRole.RECRUITER));
        assertThat(jwtService.parseAndValidateToken(token)).isEmpty();
    }
}
