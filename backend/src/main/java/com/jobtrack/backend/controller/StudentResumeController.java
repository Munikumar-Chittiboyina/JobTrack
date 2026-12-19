package com.jobtrack.backend.controller;

import com.jobtrack.backend.dto.StudentResponse;
import com.jobtrack.backend.security.AuthenticatedStudent;
import com.jobtrack.backend.service.ResumeService;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/student/resume")
public class StudentResumeController {

    private final ResumeService resumeService;

    public StudentResumeController(ResumeService resumeService) {
        this.resumeService = resumeService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<StudentResponse> uploadOrReplaceResume(
            @AuthenticationPrincipal AuthenticatedStudent currentStudent,
            @RequestParam("file") MultipartFile file
    ) {
        return ResponseEntity.ok(
                resumeService.uploadOrReplaceResume(currentStudent.id(), file)
        );
    }

    @GetMapping
    public ResponseEntity<Resource> getMyResume(
            @AuthenticationPrincipal AuthenticatedStudent currentStudent,
            @RequestParam(defaultValue = "false") boolean download
    ) {
        ResumeService.ResumeDownload resume = resumeService.getStudentResume(currentStudent.id());
        ContentDisposition disposition = (download
                ? ContentDisposition.attachment()
                : ContentDisposition.inline())
                .filename(resume.fileName())
                .build();

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(resume.resource());
    }

    @DeleteMapping
    public ResponseEntity<StudentResponse> deleteMyResume(
            @AuthenticationPrincipal AuthenticatedStudent currentStudent
    ) {
        return ResponseEntity.ok(resumeService.deleteStudentResume(currentStudent.id()));
    }
}
