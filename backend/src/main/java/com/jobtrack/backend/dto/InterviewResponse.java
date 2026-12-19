package com.jobtrack.backend.dto;

import com.jobtrack.backend.entity.Interview;
import com.jobtrack.backend.entity.InterviewMode;
import com.jobtrack.backend.entity.InterviewRound;
import com.jobtrack.backend.entity.InterviewStatus;
import com.jobtrack.backend.entity.Job;
import com.jobtrack.backend.entity.JobApplication;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.Student;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record InterviewResponse(
        Long id,
        Long applicationId,
        Long jobId,
        String jobTitle,
        String companyName,
        Long studentId,
        String studentName,
        String studentEmail,
        Long recruiterId,
        String recruiterName,
        InterviewRound interviewRound,
        LocalDate interviewDate,
        LocalTime interviewTime,
        InterviewMode interviewMode,
        String meetingLink,
        String location,
        String instructions,
        InterviewStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static InterviewResponse fromEntity(Interview interview) {
        JobApplication application = interview.getApplication();
        Job job = application != null ? application.getJob() : null;
        Student student = interview.getStudent();
        Recruiter recruiter = interview.getRecruiter();
        return new InterviewResponse(
                interview.getId(),
                application != null ? application.getId() : null,
                job != null ? job.getId() : null,
                interview.getJobTitle(),
                interview.getCompanyName(),
                student != null ? student.getId() : null,
                student != null ? student.getFullName() : null,
                student != null ? student.getEmail() : null,
                recruiter != null ? recruiter.getId() : null,
                recruiter != null ? recruiter.getFullName() : null,
                interview.getInterviewRound(),
                interview.getInterviewDate(),
                interview.getInterviewTime(),
                interview.getInterviewMode(),
                interview.getMeetingLink(),
                interview.getLocation(),
                interview.getInstructions(),
                interview.getStatus(),
                interview.getCreatedAt(),
                interview.getUpdatedAt()
        );
    }
}
