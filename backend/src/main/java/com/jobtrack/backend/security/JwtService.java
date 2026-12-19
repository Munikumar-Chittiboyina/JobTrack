package com.jobtrack.backend.security;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.entity.UserRole;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Compact RFC 7519 HS256 JWT generator and validator built with standard JDK cryptography.
 * Avoids extra third-party JWT dependencies while enforcing strict algorithm checking,
 * role identity verification, constant-time signature comparison, and expiration validation.
 */
@Service
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final int MIN_SECRET_BYTES = 32;
    private static final Base64.Encoder BASE64_URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder BASE64_URL_DECODER = Base64.getUrlDecoder();
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final ObjectMapper objectMapper;
    private final byte[] secretKey;
    private final long expirationMs;

    public JwtService(
            ObjectMapper objectMapper,
            @Value("${app.jwt.secret:}") String configuredSecret,
            @Value("${app.jwt.expiration-ms:86400000}") long expirationMs
    ) {
        this.objectMapper = objectMapper;
        this.expirationMs = expirationMs;
        this.secretKey = resolveSecretKey(configuredSecret);
    }

    private byte[] resolveSecretKey(String configuredSecret) {
        if (configuredSecret == null || configuredSecret.isBlank()) {
            byte[] generated = new byte[MIN_SECRET_BYTES];
            new SecureRandom().nextBytes(generated);
            log.warn("JWT_SECRET is not set. Generated an ephemeral 256-bit key for this run; "
                    + "existing tokens will become invalid on restart. Set JWT_SECRET in production.");
            return generated;
        }
        byte[] bytes = configuredSecret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "JWT_SECRET must be at least " + MIN_SECRET_BYTES + " bytes long for HS256"
            );
        }
        return bytes;
    }

    public String generateToken(Student student) {
        return createToken(student.getId(), student.getEmail(), UserRole.STUDENT);
    }

    public String generateRecruiterToken(Recruiter recruiter) {
        return createToken(recruiter.getId(), recruiter.getEmail(), UserRole.RECRUITER);
    }

    private String createToken(Long userId, String email, UserRole role) {
        long nowSeconds = Instant.now().getEpochSecond();
        long expSeconds = Instant.now().plusMillis(expirationMs).getEpochSecond();

        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", "HS256");
        header.put("typ", "JWT");

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sub", String.valueOf(userId));
        payload.put("email", email);
        payload.put("role", role.name());
        payload.put("iat", nowSeconds);
        payload.put("exp", expSeconds);

        try {
            String encodedHeader = BASE64_URL_ENCODER.encodeToString(
                    objectMapper.writeValueAsBytes(header)
            );
            String encodedPayload = BASE64_URL_ENCODER.encodeToString(
                    objectMapper.writeValueAsBytes(payload)
            );
            String signingInput = encodedHeader + "." + encodedPayload;
            String signature = BASE64_URL_ENCODER.encodeToString(sign(signingInput));
            return signingInput + "." + signature;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate JWT token", ex);
        }
    }

    /**
     * Parses a token and returns an {@link AuthenticatedStudent} only if the role is STUDENT.
     * Preserves backwards compatibility for existing student-scoped callers and tests.
     */
    public Optional<AuthenticatedStudent> parseAndValidateToken(String token) {
        return parseAuthenticatedUser(token)
                .filter(user -> user.role() == UserRole.STUDENT)
                .map(user -> new AuthenticatedStudent(user.id(), user.email()));
    }

    public Optional<AuthenticatedUser> parseAuthenticatedUser(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            return Optional.empty();
        }

        try {
            String signingInput = parts[0] + "." + parts[1];
            byte[] expectedSignature = sign(signingInput);
            byte[] providedSignature = BASE64_URL_DECODER.decode(parts[2]);
            if (!MessageDigest.isEqual(expectedSignature, providedSignature)) {
                return Optional.empty();
            }

            Map<String, Object> header = objectMapper.readValue(
                    BASE64_URL_DECODER.decode(parts[0]), MAP_TYPE
            );
            if (!"HS256".equals(header.get("alg"))) {
                return Optional.empty();
            }

            Map<String, Object> payload = objectMapper.readValue(
                    BASE64_URL_DECODER.decode(parts[1]), MAP_TYPE
            );
            Object expClaim = payload.get("exp");
            Object subClaim = payload.get("sub");
            Object emailClaim = payload.get("email");
            Object roleClaim = payload.get("role");
            if (!(expClaim instanceof Number expNumber) || !(subClaim instanceof String sub)) {
                return Optional.empty();
            }

            long nowSeconds = Instant.now().getEpochSecond();
            if (expNumber.longValue() <= nowSeconds) {
                return Optional.empty();
            }

            UserRole role = resolveRole(roleClaim);
            Long userId = Long.parseLong(sub);
            String email = emailClaim instanceof String s ? s : "";
            return Optional.of(new AuthenticatedUser(userId, email, role));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private UserRole resolveRole(Object roleClaim) {
        if (roleClaim == null) {
            // Legacy student tokens issued before role claim was added
            return UserRole.STUDENT;
        }
        if (roleClaim instanceof String roleName) {
            return UserRole.valueOf(roleName.trim().toUpperCase());
        }
        throw new IllegalArgumentException("Invalid role claim");
    }

    public long getExpirationMs() {
        return expirationMs;
    }

    private byte[] sign(String input) throws NoSuchAlgorithmException, InvalidKeyException {
        Mac mac = Mac.getInstance(HMAC_ALGORITHM);
        mac.init(new SecretKeySpec(secretKey, HMAC_ALGORITHM));
        return mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
    }
}
