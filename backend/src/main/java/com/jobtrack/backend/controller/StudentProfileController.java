package com.jobtrack.backend.controller;

import com.jobtrack.backend.dto.StudentProfileUpdateRequest;
import com.jobtrack.backend.dto.StudentResponse;
import com.jobtrack.backend.security.AuthenticatedStudent;
import com.jobtrack.backend.service.StudentProfileService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student/profile")
public class StudentProfileController {

    private final StudentProfileService studentProfileService;

    public StudentProfileController(StudentProfileService studentProfileService) {
        this.studentProfileService = studentProfileService;
    }

    @GetMapping
    public ResponseEntity<StudentResponse> getMyProfile(
            @AuthenticationPrincipal AuthenticatedStudent currentStudent
    ) {
        return ResponseEntity.ok(studentProfileService.getProfile(currentStudent.id()));
    }

    @PutMapping
    public ResponseEntity<StudentResponse> updateMyProfile(
            @AuthenticationPrincipal AuthenticatedStudent currentStudent,
            @Valid @RequestBody StudentProfileUpdateRequest request
    ) {
        return ResponseEntity.ok(
                studentProfileService.updateProfile(currentStudent.id(), request)
        );
    }
}
