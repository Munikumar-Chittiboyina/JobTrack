package com.jobtrack.backend.service;

import com.jobtrack.backend.exception.ResourceNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Handles private PDF resume storage outside public/static web folders.
 * Validates extension, content type, size (<= 5 MB), and PDF magic bytes (%PDF-),
 * uses opaque UUID filenames, and guards against path traversal on every operation.
 */
@Service
public class ResumeStorageService {

    public static final long MAX_FILE_SIZE_BYTES = 5L * 1024L * 1024L;
    private static final byte[] PDF_MAGIC_BYTES = "%PDF-".getBytes(StandardCharsets.US_ASCII);
    private static final Pattern SAFE_STORAGE_KEY = Pattern.compile("^[0-9a-fA-F\\-]{36}\\.pdf$");

    private final Path storageRoot;

    public ResumeStorageService(
            @Value("${app.upload.resume-dir:./uploads/resumes}") String uploadDir
    ) {
        this.storageRoot = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    public record StoredResume(String storageKey, String displayFileName) {
    }

    public StoredResume storePdf(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please select a PDF resume file to upload");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("Resume file must not exceed 5 MB");
        }

        String sanitizedName = sanitizeDisplayFileName(file.getOriginalFilename());
        if (!sanitizedName.toLowerCase().endsWith(".pdf")) {
            throw new IllegalArgumentException("Only PDF resume files (.pdf) are allowed");
        }

        String contentType = file.getContentType();
        if (contentType != null && !contentType.isBlank()
                && !contentType.equalsIgnoreCase("application/pdf")) {
            throw new IllegalArgumentException("Invalid file type. Only application/pdf is allowed");
        }

        verifyPdfMagicBytes(file);

        String storageKey = UUID.randomUUID() + ".pdf";
        Path targetPath = resolveSafePath(storageKey);

        try {
            Files.createDirectories(storageRoot);
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }
            return new StoredResume(storageKey, sanitizedName);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to store resume file");
        }
    }

    public Resource loadAsResource(String storageKey) {
        Path filePath = resolveSafePath(storageKey);
        if (!Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            throw new ResourceNotFoundException("Stored resume file could not be found");
        }
        try {
            return new UrlResource(filePath.toUri());
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to read stored resume file");
        }
    }

    public void deleteQuietly(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        try {
            Path filePath = resolveSafePath(storageKey);
            Files.deleteIfExists(filePath);
        } catch (Exception ignored) {
            // Do not leak filesystem errors or block replacement/deletion flows
        }
    }

    Path resolveSafePath(String storageKey) {
        if (storageKey == null || !SAFE_STORAGE_KEY.matcher(storageKey).matches()) {
            throw new IllegalArgumentException("Invalid resume file identifier");
        }
        Path resolved = storageRoot.resolve(storageKey).normalize();
        if (!resolved.startsWith(storageRoot)) {
            throw new IllegalArgumentException("Invalid resume file path");
        }
        return resolved;
    }

    String sanitizeDisplayFileName(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return "resume.pdf";
        }
        // Strip any Windows or Unix directory path segments
        String baseName = originalFilename.replace('\\', '/');
        int lastSlash = baseName.lastIndexOf('/');
        if (lastSlash >= 0) {
            baseName = baseName.substring(lastSlash + 1);
        }
        // Remove control characters, quotes, and characters unsafe in Content-Disposition
        baseName = baseName.replaceAll("[\\r\\n\"\\\\/:*?<>|\\p{Cntrl}]", "_").trim();
        if (baseName.isEmpty() || baseName.equals(".") || baseName.equals("..")) {
            return "resume.pdf";
        }
        if (baseName.length() > 180) {
            String ext = baseName.toLowerCase().endsWith(".pdf") ? ".pdf" : "";
            baseName = baseName.substring(0, 180 - ext.length()) + ext;
        }
        return baseName;
    }

    private void verifyPdfMagicBytes(MultipartFile file) {
        try (InputStream is = file.getInputStream()) {
            byte[] header = new byte[PDF_MAGIC_BYTES.length];
            int bytesRead = is.read(header);
            if (bytesRead < PDF_MAGIC_BYTES.length || !Arrays.equals(header, PDF_MAGIC_BYTES)) {
                throw new IllegalArgumentException("Uploaded file is not a valid PDF document");
            }
        } catch (IOException ex) {
            throw new IllegalArgumentException("Unable to inspect uploaded PDF file");
        }
    }
}
