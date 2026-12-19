package com.jobtrack.backend.dto;

import com.jobtrack.backend.entity.ApplicationStatus;
import com.jobtrack.backend.entity.Job;
import com.jobtrack.backend.entity.JobApplication;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.entity.WorkMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record ApplicantResponse(
        Long id,
        Long jobId,
        String jobTitle,
        String companyName,
        String location,
        WorkMode workMode,
        Long studentId,
        String studentName,
        String studentEmail,
        String resumeFileName,
        String resumeUrl,
        ApplicationStatus status,
        LocalDate appliedDate,
        String compensation,
        String notes,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static ApplicantResponse fromEntity(JobApplication application) {
        Job job = application.getJob();
        Student student = application.getStudent();
        boolean hasResume = student != null
                && student.getResumeStorageKey() != null
                && !student.getResumeStorageKey().isBlank();
        String resumeUrl = hasResume
                ? "/api/recruiter/applicants/" + application.getId() + "/resume"
                : null;
        return new ApplicantResponse(
                application.getId(),
                job != null ? job.getId() : null,
                application.getJobTitle(),
                application.getCompanyName(),
                application.getLocation(),
                application.getWorkMode(),
                student != null ? student.getId() : null,
                student != null ? student.getFullName() : null,
                student != null ? student.getEmail() : null,
                hasResume ? student.getResumeFileName() : null,
                resumeUrl,
                application.getStatus(),
                application.getAppliedDate(),
                application.getCompensation(),
                application.getNotes(),
                application.getCreatedAt(),
                application.getUpdatedAt()
        );
    }
}
