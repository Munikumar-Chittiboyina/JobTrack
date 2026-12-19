package com.jobtrack.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jobtrack.backend.dto.StudentResponse;
import com.jobtrack.backend.entity.JobApplication;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.repository.JobApplicationRepository;
import com.jobtrack.backend.repository.StudentRepository;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@ExtendWith(MockitoExtension.class)
class ResumeServiceTest {

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private JobApplicationRepository applicationRepository;

    @Mock
    private ResumeStorageService storageService;

    @InjectMocks
    private ResumeService resumeService;

    private Student createStudent(Long id, String key, String fileName) {
        Student student = new Student();
        student.setId(id);
        student.setFullName("Aarav Sharma");
        student.setEmail("aarav@example.com");
        student.setResumeStorageKey(key);
        student.setResumeFileName(fileName);
        return student;
    }

    @Test
    void uploadOrReplaceResume_replacesPreviousFileAndReturnsSafeMetadata() {
        Student existing = createStudent(1L, "11111111-1111-1111-1111-111111111111.pdf", "old.pdf");
        MockMultipartFile file = new MockMultipartFile(
                "file", "new_resume.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.US_ASCII)
        );
        when(studentRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(storageService.storePdf(file)).thenReturn(
                new ResumeStorageService.StoredResume("22222222-2222-2222-2222-222222222222.pdf", "new_resume.pdf")
        );
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

        StudentResponse response = resumeService.uploadOrReplaceResume(1L, file);

        assertThat(response.hasResume()).isTrue();
        assertThat(response.resumeFileName()).isEqualTo("new_resume.pdf");
        verify(storageService).deleteQuietly("11111111-1111-1111-1111-111111111111.pdf");
    }

    @Test
    void deleteStudentResume_clearsMetadataAndDeletesFile() {
        Student existing = createStudent(1L, "11111111-1111-1111-1111-111111111111.pdf", "old.pdf");
        when(studentRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

        StudentResponse response = resumeService.deleteStudentResume(1L);

        assertThat(response.hasResume()).isFalse();
        assertThat(response.resumeFileName()).isNull();
        verify(storageService).deleteQuietly("11111111-1111-1111-1111-111111111111.pdf");
    }

    @Test
    void getApplicantResumeForRecruiter_whenOwned_returnsResource() {
        Student student = createStudent(10L, "11111111-1111-1111-1111-111111111111.pdf", "Aarav.pdf");
        JobApplication application = new JobApplication();
        application.setId(50L);
        application.setStudent(student);

        when(applicationRepository.findByIdAndJobRecruiterId(50L, 1L))
                .thenReturn(Optional.of(application));
        when(storageService.loadAsResource("11111111-1111-1111-1111-111111111111.pdf"))
                .thenReturn(new ByteArrayResource("%PDF-1.4".getBytes(StandardCharsets.US_ASCII)));

        ResumeService.ResumeDownload download = resumeService.getApplicantResumeForRecruiter(1L, 50L);

        assertThat(download.fileName()).isEqualTo("Aarav.pdf");
        assertThat(download.resource().exists()).isTrue();
    }

    @Test
    void getApplicantResumeForRecruiter_whenNotOwned_throwsNotFound() {
        when(applicationRepository.findByIdAndJobRecruiterId(50L, 2L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> resumeService.getApplicantResumeForRecruiter(2L, 50L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getStudentResume_whenNoResumeUploaded_throwsNotFound() {
        Student student = createStudent(1L, null, null);
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));

        assertThatThrownBy(() -> resumeService.getStudentResume(1L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void uploadOrReplaceResume_deletesOldFileOnlyAfterCommit() {
        String oldKey = "11111111-1111-1111-1111-111111111111.pdf";
        String newKey = "22222222-2222-2222-2222-222222222222.pdf";
        Student existing = createStudent(1L, oldKey, "old.pdf");
        MockMultipartFile file = new MockMultipartFile(
                "file", "new.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.US_ASCII)
        );
        when(studentRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(storageService.storePdf(file)).thenReturn(
                new ResumeStorageService.StoredResume(newKey, "new.pdf")
        );
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

        TransactionSynchronizationManager.initSynchronization();
        try {
            resumeService.uploadOrReplaceResume(1L, file);

            // Must NOT delete old file before commit
            verify(storageService, never()).deleteQuietly(oldKey);
            verify(storageService, never()).deleteQuietly(newKey);

            List<TransactionSynchronization> syncs =
                    TransactionSynchronizationManager.getSynchronizations();
            syncs.forEach(TransactionSynchronization::afterCommit);
            syncs.forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_COMMITTED));

            verify(storageService).deleteQuietly(oldKey);
            verify(storageService, never()).deleteQuietly(newKey);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void uploadOrReplaceResume_whenTransactionRollsBack_cleansUpNewFileAndKeepsOldFile() {
        String oldKey = "11111111-1111-1111-1111-111111111111.pdf";
        String newKey = "22222222-2222-2222-2222-222222222222.pdf";
        Student existing = createStudent(1L, oldKey, "old.pdf");
        MockMultipartFile file = new MockMultipartFile(
                "file", "new.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.US_ASCII)
        );
        when(studentRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(storageService.storePdf(file)).thenReturn(
                new ResumeStorageService.StoredResume(newKey, "new.pdf")
        );
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

        TransactionSynchronizationManager.initSynchronization();
        try {
            resumeService.uploadOrReplaceResume(1L, file);

            List<TransactionSynchronization> syncs =
                    TransactionSynchronizationManager.getSynchronizations();
            syncs.forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

            verify(storageService).deleteQuietly(newKey);
            verify(storageService, never()).deleteQuietly(oldKey);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void uploadOrReplaceResume_whenSaveThrowsWithoutSync_cleansUpNewFileAndKeepsOldFile() {
        String oldKey = "11111111-1111-1111-1111-111111111111.pdf";
        String newKey = "22222222-2222-2222-2222-222222222222.pdf";
        Student existing = createStudent(1L, oldKey, "old.pdf");
        MockMultipartFile file = new MockMultipartFile(
                "file", "new.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.US_ASCII)
        );
        when(studentRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(storageService.storePdf(file)).thenReturn(
                new ResumeStorageService.StoredResume(newKey, "new.pdf")
        );
        when(studentRepository.save(any(Student.class)))
                .thenThrow(new RuntimeException("Simulated DB failure"));

        assertThatThrownBy(() -> resumeService.uploadOrReplaceResume(1L, file))
                .isInstanceOf(RuntimeException.class);
        verify(storageService).deleteQuietly(newKey);
        verify(storageService, never()).deleteQuietly(oldKey);
    }

    @Test
    void deleteStudentResume_deletesFileOnlyAfterCommitAndPreservesOnRollback() {
        String oldKey = "11111111-1111-1111-1111-111111111111.pdf";
        Student existing = createStudent(1L, oldKey, "old.pdf");
        when(studentRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

        // Rollback case: old file must NOT be deleted
        TransactionSynchronizationManager.initSynchronization();
        try {
            resumeService.deleteStudentResume(1L);
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
            verify(storageService, never()).deleteQuietly(oldKey);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }

        // Commit case: use a fresh student instance since the rollback call mutated `existing`
        Student freshStudent = createStudent(1L, oldKey, "old.pdf");
        when(studentRepository.findById(1L)).thenReturn(Optional.of(freshStudent));

        TransactionSynchronizationManager.initSynchronization();
        try {
            resumeService.deleteStudentResume(1L);
            verify(storageService, never()).deleteQuietly(oldKey);
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(TransactionSynchronization::afterCommit);
            verify(storageService).deleteQuietly(oldKey);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
