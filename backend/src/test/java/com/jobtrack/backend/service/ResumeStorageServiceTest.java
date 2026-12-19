package com.jobtrack.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jobtrack.backend.exception.ResourceNotFoundException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

class ResumeStorageServiceTest {

    @TempDir
    Path tempDir;

    private byte[] validPdfBytes() {
        return "%PDF-1.4\n1 0 obj<<>>endobj\ntrailer<<>>\n%%EOF".getBytes(StandardCharsets.US_ASCII);
    }

    @Test
    void storePdf_savesValidPdfWithOpaqueUuidKeyAndSanitizedName() {
        ResumeStorageService storage = new ResumeStorageService(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "../../evil\\Aarav_Resume.pdf",
                "application/pdf",
                validPdfBytes()
        );

        ResumeStorageService.StoredResume stored = storage.storePdf(file);

        assertThat(stored.displayFileName()).isEqualTo("Aarav_Resume.pdf");
        assertThat(stored.storageKey()).matches("^[0-9a-fA-F\\-]{36}\\.pdf$");
        assertThat(Files.exists(tempDir.resolve(stored.storageKey()))).isTrue();
    }

    @Test
    void storePdf_rejectsEmptyFile() {
        ResumeStorageService storage = new ResumeStorageService(tempDir.toString());
        MockMultipartFile empty = new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]);

        assertThatThrownBy(() -> storage.storePdf(empty))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("select a PDF");
    }

    @Test
    void storePdf_rejectsNonPdfExtensionAndFakeMagicBytes() {
        ResumeStorageService storage = new ResumeStorageService(tempDir.toString());
        MockMultipartFile txtFile = new MockMultipartFile(
                "file", "resume.txt", "text/plain", validPdfBytes()
        );
        MockMultipartFile fakePdf = new MockMultipartFile(
                "file", "malware.pdf", "application/pdf", "not actually a pdf".getBytes(StandardCharsets.UTF_8)
        );

        assertThatThrownBy(() -> storage.storePdf(txtFile))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Only PDF");
        assertThatThrownBy(() -> storage.storePdf(fakePdf))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not a valid PDF");
    }

    @Test
    void storePdf_rejectsFileLargerThan5Mb() {
        ResumeStorageService storage = new ResumeStorageService(tempDir.toString());
        byte[] oversized = new byte[(int) ResumeStorageService.MAX_FILE_SIZE_BYTES + 1];
        System.arraycopy("%PDF-".getBytes(StandardCharsets.US_ASCII), 0, oversized, 0, 5);
        MockMultipartFile bigFile = new MockMultipartFile(
                "file", "big.pdf", "application/pdf", oversized
        );

        assertThatThrownBy(() -> storage.storePdf(bigFile))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("5 MB");
    }

    @Test
    void resolveSafePath_blocksPathTraversalAttempts() {
        ResumeStorageService storage = new ResumeStorageService(tempDir.toString());

        assertThatThrownBy(() -> storage.resolveSafePath("../../etc/passwd"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.resolveSafePath("..\\secret.pdf"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.resolveSafePath("not-a-uuid.pdf"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void loadAsResource_whenFileMissing_throwsResourceNotFoundWithoutPathLeak() {
        ResumeStorageService storage = new ResumeStorageService(tempDir.toString());
        String missingKey = "11111111-1111-1111-1111-111111111111.pdf";

        assertThatThrownBy(() -> storage.loadAsResource(missingKey))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Stored resume file could not be found")
                .satisfies(ex -> {
                    assertThat(ex.getMessage()).doesNotContain(tempDir.toString());
                    assertThat(ex.getMessage()).doesNotContain(missingKey);
                });
    }
}
