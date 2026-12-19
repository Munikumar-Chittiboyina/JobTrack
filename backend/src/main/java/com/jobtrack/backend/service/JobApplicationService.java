package com.jobtrack.backend.service;

import com.jobtrack.backend.dto.JobApplicationRequest;
import com.jobtrack.backend.dto.JobApplicationResponse;
import com.jobtrack.backend.entity.ApplicationStatus;
import com.jobtrack.backend.entity.Job;
import com.jobtrack.backend.entity.JobApplication;
import com.jobtrack.backend.entity.JobStatus;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.exception.DuplicateApplicationException;
import com.jobtrack.backend.exception.ResourceConflictException;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.repository.InterviewRepository;
import com.jobtrack.backend.repository.JobApplicationRepository;
import com.jobtrack.backend.repository.JobRepository;
import com.jobtrack.backend.repository.StudentRepository;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobApplicationService {

    private final JobApplicationRepository repository;
    private final StudentRepository studentRepository;
    private final JobRepository jobRepository;
    private final InterviewRepository interviewRepository;

    public JobApplicationService(
            JobApplicationRepository repository,
            StudentRepository studentRepository,
            JobRepository jobRepository,
            InterviewRepository interviewRepository
    ) {
        this.repository = repository;
        this.studentRepository = studentRepository;
        this.jobRepository = jobRepository;
        this.interviewRepository = interviewRepository;
    }

    @Transactional(readOnly = true)
    public List<JobApplicationResponse> getAllApplications(
            Long studentId,
            String search,
            String statusParam
    ) {
        String normalizedSearch = normalizeBlankToNull(search);
        ApplicationStatus status = (statusParam == null || statusParam.isBlank() || statusParam.equalsIgnoreCase("ALL"))
                ? null
                : ApplicationStatus.fromValue(statusParam);

        List<JobApplication> applications;
        if (normalizedSearch == null && status == null) {
            applications = repository.findByStudentIdOrderByAppliedDateDescCreatedAtDesc(studentId);
        } else {
            applications = repository.searchStudentApplications(studentId, normalizedSearch, status);
        }

        return applications.stream()
                .map(JobApplicationResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public JobApplicationResponse getApplicationById(Long studentId, Long id) {
        JobApplication application = findOwnedOrThrow(studentId, id);
        return JobApplicationResponse.fromEntity(application);
    }

    @Transactional
    public JobApplicationResponse createApplication(Long studentId, JobApplicationRequest request) {
        Student owner = findStudentOrThrow(studentId);

        JobApplication entity = new JobApplication();
        entity.setStudent(owner);
        applyRequest(entity, request);
        JobApplication saved = repository.save(entity);
        return JobApplicationResponse.fromEntity(saved);
    }

    @Transactional
    public JobApplicationResponse applyToJob(Long studentId, Long jobId) {
        Student student = findStudentOrThrow(studentId);
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Job posting not found with id: " + jobId
                ));

        if (job.getStatus() != JobStatus.PUBLISHED) {
            throw new IllegalArgumentException(
                    "This job posting is not currently accepting applications"
            );
        }

        if (repository.existsByStudentIdAndJobId(studentId, jobId)) {
            throw new DuplicateApplicationException(
                    "You have already applied to this job"
            );
        }

        JobApplication application = new JobApplication();
        application.setStudent(student);
        application.setJob(job);
        application.setJobTitle(job.getJobTitle());
        application.setCompanyName(job.getCompanyName());
        application.setLocation(job.getLocation());
        application.setWorkMode(job.getWorkMode());
        application.setStatus(ApplicationStatus.APPLIED);
        application.setAppliedDate(LocalDate.now());
        application.setCompensation(job.getSalaryRange());
        application.setNotes("Applied through JobTrack Browse Jobs.");

        JobApplication saved = repository.save(application);
        return JobApplicationResponse.fromEntity(saved);
    }

    @Transactional
    public JobApplicationResponse updateApplication(
            Long studentId,
            Long id,
            JobApplicationRequest request
    ) {
        JobApplication existing = findOwnedOrThrow(studentId, id);
        if (existing.getJob() != null) {
            if (request.status() != null && request.status() != existing.getStatus()) {
                throw new IllegalArgumentException(
                        "Students cannot change the status of a job-linked application"
                );
            }
            // Only student-owned notes may be edited on recruiter-linked job applications.
            existing.setNotes(normalizeBlankToNull(request.notes()));
        } else {
            applyRequest(existing, request);
        }
        JobApplication updated = repository.save(existing);
        return JobApplicationResponse.fromEntity(updated);
    }

    @Transactional
    public void deleteApplication(Long studentId, Long id) {
        JobApplication existing = findOwnedOrThrow(studentId, id);
        if (existing.getJob() != null && interviewRepository.existsByApplicationId(existing.getId())) {
            throw new ResourceConflictException(
                    "This application cannot be deleted because interviews have already been scheduled for it"
            );
        }
        repository.delete(existing);
    }

    private Student findStudentOrThrow(Long studentId) {
        return studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Student account not found with id: " + studentId
                ));
    }

    private JobApplication findOwnedOrThrow(Long studentId, Long id) {
        return repository.findByIdAndStudentId(id, studentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Job application not found with id: " + id
                ));
    }

    private void applyRequest(JobApplication entity, JobApplicationRequest request) {
        entity.setCompanyName(request.companyName().trim());
        entity.setJobTitle(request.jobTitle().trim());
        entity.setLocation(normalizeBlankToNull(request.location()));
        entity.setWorkMode(request.workMode());
        entity.setStatus(request.status());
        entity.setAppliedDate(request.appliedDate());
        entity.setCompensation(normalizeBlankToNull(request.compensation()));
        entity.setJobUrl(normalizeBlankToNull(request.jobUrl()));
        entity.setNotes(normalizeBlankToNull(request.notes()));
    }

    private String normalizeBlankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
