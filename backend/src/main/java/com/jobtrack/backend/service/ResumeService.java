package com.jobtrack.backend.service;

import com.jobtrack.backend.dto.StudentResponse;
import com.jobtrack.backend.entity.JobApplication;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.repository.JobApplicationRepository;
import com.jobtrack.backend.repository.StudentRepository;
import java.time.LocalDateTime;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ResumeService {

    public record ResumeDownload(Resource resource, String fileName) {
    }

    private final StudentRepository studentRepository;
    private final JobApplicationRepository applicationRepository;
    private final ResumeStorageService storageService;

    public ResumeService(
            StudentRepository studentRepository,
            JobApplicationRepository applicationRepository,
            ResumeStorageService storageService
    ) {
        this.studentRepository = studentRepository;
        this.applicationRepository = applicationRepository;
        this.storageService = storageService;
    }

    @Transactional
    public StudentResponse uploadOrReplaceResume(Long studentId, MultipartFile file) {
        Student student = findStudentOrThrow(studentId);
        String previousStorageKey = student.getResumeStorageKey();

        ResumeStorageService.StoredResume stored = storageService.storePdf(file);
        String newStorageKey = stored.storageKey();
        deleteOnRollback(newStorageKey);

        student.setResumeStorageKey(newStorageKey);
        student.setResumeFileName(stored.displayFileName());
        student.setResumeUploadedAt(LocalDateTime.now());

        Student saved;
        try {
            saved = studentRepository.save(student);
        } catch (RuntimeException ex) {
            if (!TransactionSynchronizationManager.isSynchronizationActive()) {
                storageService.deleteQuietly(newStorageKey);
            }
            throw ex;
        }

        if (previousStorageKey != null && !previousStorageKey.equals(newStorageKey)) {
            deleteAfterCommit(previousStorageKey);
        }
        return StudentResponse.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public ResumeDownload getStudentResume(Long studentId) {
        Student student = findStudentOrThrow(studentId);
        return buildDownloadForStudent(student);
    }

    @Transactional
    public StudentResponse deleteStudentResume(Long studentId) {
        Student student = findStudentOrThrow(studentId);
        String previousStorageKey = student.getResumeStorageKey();

        student.setResumeStorageKey(null);
        student.setResumeFileName(null);
        student.setResumeUploadedAt(null);

        Student saved = studentRepository.save(student);
        deleteAfterCommit(previousStorageKey);
        return StudentResponse.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public ResumeDownload getApplicantResumeForRecruiter(Long recruiterId, Long applicationId) {
        JobApplication application = applicationRepository
                .findByIdAndJobRecruiterId(applicationId, recruiterId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Applicant application not found with id: " + applicationId
                ));
        Student student = application.getStudent();
        if (student == null) {
            throw new ResourceNotFoundException("Resume not found for this application");
        }
        return buildDownloadForStudent(student);
    }

    private ResumeDownload buildDownloadForStudent(Student student) {
        String storageKey = student.getResumeStorageKey();
        if (storageKey == null || storageKey.isBlank()) {
            throw new ResourceNotFoundException("No resume has been uploaded yet");
        }
        Resource resource = storageService.loadAsResource(storageKey);
        String fileName = student.getResumeFileName() != null
                ? student.getResumeFileName()
                : "resume.pdf";
        return new ResumeDownload(resource, fileName);
    }

    private Student findStudentOrThrow(Long studentId) {
        return studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student account not found"));
    }

    private void deleteAfterCommit(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            storageService.deleteQuietly(storageKey);
                        }
                    }
            );
        } else {
            storageService.deleteQuietly(storageKey);
        }
    }

    private void deleteOnRollback(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCompletion(int status) {
                            if (status == TransactionSynchronization.STATUS_ROLLED_BACK) {
                                storageService.deleteQuietly(storageKey);
                            }
                        }
                    }
            );
        }
    }
}
