package com.jobtrack.backend.exception;

import static org.assertj.core.api.Assertions.assertThat;

import com.jobtrack.backend.dto.ErrorResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void handleGenericException_logsSafeSummaryWithoutSecretsOrQueryStrings(
            CapturedOutput output
    ) {
        MockHttpServletRequest request =
                new MockHttpServletRequest("POST", "/api/auth/reset-password");
        request.setQueryString("token=super-secret-reset-token");
        RuntimeException exception = new RuntimeException(
                "Password=mySecretPassword jwt=eyJhbGciOiJIUzI1NiJ9.abc user@example.com",
                new IllegalStateException("Internal SQL error with credentials")
        );

        ResponseEntity<ErrorResponse> response = handler.handleGenericException(exception, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo(500);
        assertThat(response.getBody().message()).isEqualTo("An unexpected error occurred");
        assertThat(output.getOut())
                .contains("Unhandled server exception on POST /api/auth/reset-password")
                .contains("reason=RuntimeException")
                .contains("cause=IllegalStateException")
                .doesNotContain("super-secret-reset-token")
                .doesNotContain("mySecretPassword")
                .doesNotContain("eyJhbGciOiJIUzI1NiJ9")
                .doesNotContain("user@example.com")
                .doesNotContain("Internal SQL error");
    }
}
