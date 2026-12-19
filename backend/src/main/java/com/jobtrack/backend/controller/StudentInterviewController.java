package com.jobtrack.backend.controller;

import com.jobtrack.backend.dto.InterviewResponse;
import com.jobtrack.backend.security.AuthenticatedStudent;
import com.jobtrack.backend.service.InterviewService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student/interviews")
public class StudentInterviewController {

    private final InterviewService interviewService;

    public StudentInterviewController(InterviewService interviewService) {
        this.interviewService = interviewService;
    }

    @GetMapping
    public ResponseEntity<List<InterviewResponse>> getMyInterviews(
            @AuthenticationPrincipal AuthenticatedStudent currentStudent
    ) {
        return ResponseEntity.ok(interviewService.getStudentInterviews(currentStudent.id()));
    }
}
