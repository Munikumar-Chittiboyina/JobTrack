package com.jobtrack.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jobtrack.backend.dto.JobApplicationRequest;
import com.jobtrack.backend.dto.JobApplicationResponse;
import com.jobtrack.backend.entity.ApplicationStatus;
import com.jobtrack.backend.entity.Job;
import com.jobtrack.backend.entity.JobApplication;
import com.jobtrack.backend.entity.JobStatus;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.entity.WorkMode;
import com.jobtrack.backend.exception.DuplicateApplicationException;
import com.jobtrack.backend.exception.ResourceConflictException;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.repository.InterviewRepository;
import com.jobtrack.backend.repository.JobApplicationRepository;
import com.jobtrack.backend.repository.JobRepository;
import com.jobtrack.backend.repository.StudentRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class JobApplicationServiceTest {

    private static final Long STUDENT_A = 1L;
    private static final Long STUDENT_B = 2L;

    @Mock
    private JobApplicationRepository repository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private JobRepository jobRepository;

    @Mock
    private InterviewRepository interviewRepository;

    @InjectMocks
    private JobApplicationService service;

    private Student createStudent(Long id, String email) {
        Student student = new Student();
        student.setId(id);
        student.setEmail(email);
        student.setFullName("Student " + id);
        return student;
    }

    private Job createJob(Long id, JobStatus status) {
        Job job = new Job();
        job.setId(id);
        job.setJobTitle("Backend Engineer");
        job.setCompanyName("Stripe");
        job.setLocation("Bengaluru");
        job.setWorkMode(WorkMode.HYBRID);
        job.setSalaryRange("₹22L – ₹30L");
        job.setStatus(status);
        return job;
    }

    private JobApplication createEntity(Long id, Student owner) {
        JobApplication entity = new JobApplication();
        entity.setId(id);
        entity.setStudent(owner);
        entity.setCompanyName("Atlassian");
        entity.setJobTitle("Full Stack Developer");
        entity.setLocation("Remote");
        entity.setWorkMode(WorkMode.REMOTE);
        entity.setStatus(ApplicationStatus.APPLIED);
        entity.setAppliedDate(LocalDate.of(2026, 12, 10));
        entity.setCompensation("₹28L – ₹36L");
        entity.setJobUrl("https://atlassian.com/careers");
        entity.setNotes("Submitted application");
        entity.setCreatedAt(LocalDateTime.of(2026, 12, 10, 9, 0));
        entity.setUpdatedAt(LocalDateTime.of(2026, 12, 10, 9, 0));
        return entity;
    }

    private JobApplicationRequest createRequest(String company, ApplicationStatus status) {
        return new JobApplicationRequest(
                company,
                "Full Stack Developer",
                " Remote ",
                WorkMode.REMOTE,
                status,
                LocalDate.of(2026, 12, 10),
                " ",
                "",
                "Submitted application"
        );
    }

    @Test
    void getAllApplications_withoutFilters_scopesToStudent() {
        Student studentA = createStudent(STUDENT_A, "a@example.com");
        when(repository.findByStudentIdOrderByAppliedDateDescCreatedAtDesc(STUDENT_A))
                .thenReturn(List.of(createEntity(1L, studentA)));

        List<JobApplicationResponse> result = service.getAllApplications(STUDENT_A, null, null);

        assertThat(result).hasSize(1);
        verify(repository).findByStudentIdOrderByAppliedDateDescCreatedAtDesc(STUDENT_A);
    }

    @Test
    void getAllApplications_withSearchAndStatus_scopesToStudent() {
        Student studentA = createStudent(STUDENT_A, "a@example.com");
        when(repository.searchStudentApplications(STUDENT_A, "Atlassian", ApplicationStatus.APPLIED))
                .thenReturn(List.of(createEntity(1L, studentA)));

        List<JobApplicationResponse> result =
                service.getAllApplications(STUDENT_A, "  Atlassian  ", "Applied");

        assertThat(result).hasSize(1);
        verify(repository).searchStudentApplications(STUDENT_A, "Atlassian", ApplicationStatus.APPLIED);
    }

    @Test
    void getApplicationById_whenOwnedByAnotherStudent_throwsNotFound() {
        when(repository.findByIdAndStudentId(1L, STUDENT_B)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getApplicationById(STUDENT_B, 1L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createApplication_assignsAuthenticatedStudentAndNormalizesFields() {
        Student studentA = createStudent(STUDENT_A, "a@example.com");
        when(studentRepository.findById(STUDENT_A)).thenReturn(Optional.of(studentA));
        when(repository.save(any(JobApplication.class))).thenAnswer(invocation -> {
            JobApplication saved = invocation.getArgument(0);
            assertThat(saved.getStudent()).isSameAs(studentA);
            assertThat(saved.getJob()).isNull();
            saved.setId(5L);
            return saved;
        });

        JobApplicationResponse response = service.createApplication(
                STUDENT_A,
                createRequest("  Atlassian  ", ApplicationStatus.APPLIED)
        );

        assertThat(response.id()).isEqualTo(5L);
        assertThat(response.jobId()).isNull();
        assertThat(response.companyName()).isEqualTo("Atlassian");
        assertThat(response.compensation()).isNull();
        assertThat(response.jobUrl()).isNull();
    }

    @Test
    void applyToJob_whenPublishedAndNotYetApplied_createsLinkedApplication() {
        Student studentA = createStudent(STUDENT_A, "a@example.com");
        Job publishedJob = createJob(20L, JobStatus.PUBLISHED);
        when(studentRepository.findById(STUDENT_A)).thenReturn(Optional.of(studentA));
        when(jobRepository.findById(20L)).thenReturn(Optional.of(publishedJob));
        when(repository.existsByStudentIdAndJobId(STUDENT_A, 20L)).thenReturn(false);
        when(repository.save(any(JobApplication.class))).thenAnswer(inv -> {
            JobApplication saved = inv.getArgument(0);
            assertThat(saved.getStudent()).isSameAs(studentA);
            assertThat(saved.getJob()).isSameAs(publishedJob);
            assertThat(saved.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
            saved.setId(101L);
            return saved;
        });

        JobApplicationResponse response = service.applyToJob(STUDENT_A, 20L);

        assertThat(response.id()).isEqualTo(101L);
        assertThat(response.jobId()).isEqualTo(20L);
        assertThat(response.jobTitle()).isEqualTo("Backend Engineer");
        assertThat(response.companyName()).isEqualTo("Stripe");
        assertThat(response.location()).isEqualTo("Bengaluru");
        assertThat(response.status()).isEqualTo(ApplicationStatus.APPLIED);
    }

    @Test
    void applyToJob_whenAlreadyApplied_throwsDuplicateApplicationException() {
        Student studentA = createStudent(STUDENT_A, "a@example.com");
        Job publishedJob = createJob(20L, JobStatus.PUBLISHED);
        when(studentRepository.findById(STUDENT_A)).thenReturn(Optional.of(studentA));
        when(jobRepository.findById(20L)).thenReturn(Optional.of(publishedJob));
        when(repository.existsByStudentIdAndJobId(STUDENT_A, 20L)).thenReturn(true);

        assertThatThrownBy(() -> service.applyToJob(STUDENT_A, 20L))
                .isInstanceOf(DuplicateApplicationException.class)
                .hasMessageContaining("already applied");
        verify(repository, never()).save(any(JobApplication.class));
    }

    @Test
    void applyToJob_whenDraftOrClosed_throwsIllegalArgumentException() {
        Student studentA = createStudent(STUDENT_A, "a@example.com");
        when(studentRepository.findById(STUDENT_A)).thenReturn(Optional.of(studentA));
        when(jobRepository.findById(30L)).thenReturn(Optional.of(createJob(30L, JobStatus.DRAFT)));
        when(jobRepository.findById(31L)).thenReturn(Optional.of(createJob(31L, JobStatus.CLOSED)));

        assertThatThrownBy(() -> service.applyToJob(STUDENT_A, 30L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not currently accepting");
        assertThatThrownBy(() -> service.applyToJob(STUDENT_A, 31L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not currently accepting");
        verify(repository, never()).save(any(JobApplication.class));
    }

    @Test
    void applyToJob_whenJobMissing_throwsResourceNotFound() {
        Student studentA = createStudent(STUDENT_A, "a@example.com");
        when(studentRepository.findById(STUDENT_A)).thenReturn(Optional.of(studentA));
        when(jobRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.applyToJob(STUDENT_A, 999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateApplication_whenNotOwned_throwsNotFound() {
        when(repository.findByIdAndStudentId(1L, STUDENT_B)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateApplication(
                STUDENT_B,
                1L,
                createRequest("Atlassian Corp", ApplicationStatus.OFFER)
        )).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateApplication_whenJobLinked_allowsNotesOnlyAndPreservesRecruiterFields() {
        Student studentA = createStudent(STUDENT_A, "a@example.com");
        Job linkedJob = createJob(20L, JobStatus.PUBLISHED);
        JobApplication existing = createEntity(1L, studentA);
        existing.setJob(linkedJob);
        existing.setCompanyName("Stripe");
        existing.setJobTitle("Backend Engineer");
        existing.setLocation("Bengaluru");
        existing.setWorkMode(WorkMode.HYBRID);
        existing.setStatus(ApplicationStatus.APPLIED);
        existing.setAppliedDate(LocalDate.of(2026, 12, 1));
        existing.setCompensation("₹22L – ₹30L");
        existing.setJobUrl("https://stripe.com/jobs/20");

        when(repository.findByIdAndStudentId(1L, STUDENT_A)).thenReturn(Optional.of(existing));
        when(repository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

        JobApplicationRequest tamperRequest = new JobApplicationRequest(
                "Fake Company",
                "Fake Title",
                "Fake City",
                WorkMode.REMOTE,
                ApplicationStatus.APPLIED,
                LocalDate.of(2020, 1, 1),
                "₹99L",
                "https://evil.example.com",
                "  Updated personal notes  "
        );

        JobApplicationResponse updated = service.updateApplication(STUDENT_A, 1L, tamperRequest);

        assertThat(updated.companyName()).isEqualTo("Stripe");
        assertThat(updated.jobTitle()).isEqualTo("Backend Engineer");
        assertThat(updated.location()).isEqualTo("Bengaluru");
        assertThat(updated.workMode()).isEqualTo(WorkMode.HYBRID);
        assertThat(updated.status()).isEqualTo(ApplicationStatus.APPLIED);
        assertThat(updated.appliedDate()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(updated.compensation()).isEqualTo("₹22L – ₹30L");
        assertThat(updated.jobUrl()).isEqualTo("https://stripe.com/jobs/20");
        assertThat(updated.notes()).isEqualTo("Updated personal notes");
    }

    @Test
    void updateApplication_whenJobLinked_rejectsStatusTampering() {
        Student studentA = createStudent(STUDENT_A, "a@example.com");
        JobApplication existing = createEntity(1L, studentA);
        existing.setJob(createJob(20L, JobStatus.PUBLISHED));
        existing.setStatus(ApplicationStatus.APPLIED);

        when(repository.findByIdAndStudentId(1L, STUDENT_A)).thenReturn(Optional.of(existing));

        for (ApplicationStatus tamperedStatus : new ApplicationStatus[]{
                ApplicationStatus.SELECTED,
                ApplicationStatus.SHORTLISTED,
                ApplicationStatus.REJECTED,
                ApplicationStatus.INTERVIEW,
                ApplicationStatus.OFFER,
                ApplicationStatus.SAVED
        }) {
            JobApplicationRequest request = createRequest("Stripe", tamperedStatus);
            assertThatThrownBy(() -> service.updateApplication(STUDENT_A, 1L, request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("cannot change the status");
        }
        verify(repository, never()).save(any(JobApplication.class));
    }

    @Test
    void deleteApplication_whenJobLinkedWithInterviews_throwsResourceConflict() {
        Student studentA = createStudent(STUDENT_A, "a@example.com");
        JobApplication existing = createEntity(1L, studentA);
        existing.setJob(createJob(20L, JobStatus.PUBLISHED));
        when(repository.findByIdAndStudentId(1L, STUDENT_A)).thenReturn(Optional.of(existing));
        when(interviewRepository.existsByApplicationId(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.deleteApplication(STUDENT_A, 1L))
                .isInstanceOf(ResourceConflictException.class)
                .hasMessageContaining("interviews");
        verify(repository, never()).delete(any(JobApplication.class));
    }

    @Test
    void deleteApplication_whenJobLinkedWithoutInterviews_deletesSuccessfully() {
        Student studentA = createStudent(STUDENT_A, "a@example.com");
        JobApplication existing = createEntity(1L, studentA);
        existing.setJob(createJob(20L, JobStatus.PUBLISHED));
        when(repository.findByIdAndStudentId(1L, STUDENT_A)).thenReturn(Optional.of(existing));
        when(interviewRepository.existsByApplicationId(1L)).thenReturn(false);

        service.deleteApplication(STUDENT_A, 1L);

        verify(repository).delete(existing);
    }

    @Test
    void deleteApplication_deletesOwnedEntity() {
        Student studentA = createStudent(STUDENT_A, "a@example.com");
        JobApplication existing = createEntity(1L, studentA);
        when(repository.findByIdAndStudentId(1L, STUDENT_A)).thenReturn(Optional.of(existing));

        service.deleteApplication(STUDENT_A, 1L);

        verify(repository).delete(existing);
    }
}
