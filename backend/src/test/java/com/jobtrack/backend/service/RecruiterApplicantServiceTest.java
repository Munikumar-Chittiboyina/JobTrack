package com.jobtrack.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jobtrack.backend.dto.ApplicantResponse;
import com.jobtrack.backend.dto.UpdateApplicantStatusRequest;
import com.jobtrack.backend.entity.ApplicationStatus;
import com.jobtrack.backend.entity.Job;
import com.jobtrack.backend.entity.JobApplication;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.entity.WorkMode;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.repository.JobApplicationRepository;
import com.jobtrack.backend.repository.JobRepository;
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
class RecruiterApplicantServiceTest {

    private static final Long RECRUITER_A = 1L;
    private static final Long RECRUITER_B = 2L;

    @Mock
    private JobApplicationRepository applicationRepository;

    @Mock
    private JobRepository jobRepository;

    @InjectMocks
    private RecruiterApplicantService service;

    private JobApplication sampleApplication(Long appId, Long jobId, Long recruiterId, ApplicationStatus status) {
        Recruiter recruiter = new Recruiter();
        recruiter.setId(recruiterId);

        Job job = new Job();
        job.setId(jobId);
        job.setRecruiter(recruiter);
        job.setJobTitle("Backend Engineer");
        job.setCompanyName("Stripe");

        Student student = new Student();
        student.setId(10L);
        student.setFullName("Aarav Sharma");
        student.setEmail("aarav@example.com");

        JobApplication application = new JobApplication();
        application.setId(appId);
        application.setJob(job);
        application.setStudent(student);
        application.setJobTitle("Backend Engineer");
        application.setCompanyName("Stripe");
        application.setLocation("Bengaluru");
        application.setWorkMode(WorkMode.HYBRID);
        application.setStatus(status);
        application.setAppliedDate(LocalDate.of(2026, 12, 19));
        application.setCreatedAt(LocalDateTime.of(2026, 12, 19, 21, 50));
        application.setUpdatedAt(LocalDateTime.of(2026, 12, 19, 21, 50));
        return application;
    }

    @Test
    void getApplicants_forSpecificOwnedJob_returnsApplicants() {
        Job ownedJob = new Job();
        ownedJob.setId(5L);
        when(jobRepository.findByIdAndRecruiterId(5L, RECRUITER_A)).thenReturn(Optional.of(ownedJob));
        when(applicationRepository.findApplicantsForRecruiter(
                RECRUITER_A, 5L, "aarav", ApplicationStatus.APPLIED, null, null, null
        )).thenReturn(List.of(sampleApplication(100L, 5L, RECRUITER_A, ApplicationStatus.APPLIED)));

        List<ApplicantResponse> result =
                service.getApplicants(RECRUITER_A, 5L, " aarav ", "applied");

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().studentName()).isEqualTo("Aarav Sharma");
        assertThat(result.getFirst().studentEmail()).isEqualTo("aarav@example.com");
        assertThat(result.getFirst().jobId()).isEqualTo(5L);
    }

    @Test
    void getApplicants_withEmailJobTitleAndCombinedFilters_forwardsNormalizedParams() {
        Job ownedJob = new Job();
        ownedJob.setId(5L);
        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 31);

        when(jobRepository.findByIdAndRecruiterId(5L, RECRUITER_A)).thenReturn(Optional.of(ownedJob));
        when(applicationRepository.findApplicantsForRecruiter(
                RECRUITER_A, 5L, "backend", ApplicationStatus.SHORTLISTED, true, from, to
        )).thenReturn(List.of(sampleApplication(101L, 5L, RECRUITER_A, ApplicationStatus.SHORTLISTED)));

        List<ApplicantResponse> result = service.getApplicants(
                RECRUITER_A, 5L, "  backend  ", "shortlisted", true, from, to
        );

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().jobTitle()).isEqualTo("Backend Engineer");
        assertThat(result.getFirst().status()).isEqualTo(ApplicationStatus.SHORTLISTED);

        when(applicationRepository.findApplicantsForRecruiter(
                RECRUITER_A, null, "aarav@example.com", null, false, null, null
        )).thenReturn(List.of());

        List<ApplicantResponse> emptyResult = service.getApplicants(
                RECRUITER_A, null, "aarav@example.com", "ALL", false, null, null
        );
        assertThat(emptyResult).isEmpty();
    }

    @Test
    void getApplicants_validatesDisallowedStatusDateRangeAndSearchLength() {
        assertThatThrownBy(() -> service.getApplicants(RECRUITER_A, null, null, "SAVED"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Allowed values");

        assertThatThrownBy(() -> service.getApplicants(
                RECRUITER_A,
                null,
                null,
                null,
                null,
                LocalDate.of(2026, 12, 20),
                LocalDate.of(2026, 12, 10)
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("appliedFrom");

        String tooLongSearch = "a".repeat(151);
        assertThatThrownBy(() -> service.getApplicants(RECRUITER_A, null, tooLongSearch, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("150");

        verify(applicationRepository, never()).findApplicantsForRecruiter(
                any(), any(), any(), any(), any(), any(), any()
        );
    }

    @Test
    void getApplicants_forAnotherRecruitersJob_throwsNotFound() {
        when(jobRepository.findByIdAndRecruiterId(5L, RECRUITER_B)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getApplicants(RECRUITER_B, 5L, null, null))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(applicationRepository, never()).findApplicantsForRecruiter(
                any(), any(), any(), any(), any(), any(), any()
        );
    }

    @Test
    void getApplicantById_whenNotOwned_throwsNotFound() {
        when(applicationRepository.findByIdAndJobRecruiterId(100L, RECRUITER_B))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getApplicantById(RECRUITER_B, 100L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateApplicantStatus_updatesAndPersistsStatus() {
        JobApplication existing = sampleApplication(100L, 5L, RECRUITER_A, ApplicationStatus.APPLIED);
        when(applicationRepository.findByIdAndJobRecruiterId(100L, RECRUITER_A))
                .thenReturn(Optional.of(existing));
        when(applicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

        ApplicantResponse updated = service.updateApplicantStatus(
                RECRUITER_A,
                100L,
                new UpdateApplicantStatusRequest(ApplicationStatus.SHORTLISTED)
        );
        assertThat(updated.status()).isEqualTo(ApplicationStatus.SHORTLISTED);

        ApplicantResponse selected = service.updateApplicantStatus(
                RECRUITER_A,
                100L,
                new UpdateApplicantStatusRequest(ApplicationStatus.SELECTED)
        );
        assertThat(selected.status()).isEqualTo(ApplicationStatus.SELECTED);
    }

    @Test
    void updateApplicantStatus_withDisallowedStatus_throwsIllegalArgument() {
        assertThatThrownBy(() -> service.updateApplicantStatus(
                RECRUITER_A,
                100L,
                new UpdateApplicantStatusRequest(ApplicationStatus.SAVED)
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Allowed values");
        verify(applicationRepository, never()).save(any(JobApplication.class));
    }

    @Test
    void updateApplicantStatus_whenNotOwned_throwsNotFound() {
        when(applicationRepository.findByIdAndJobRecruiterId(100L, RECRUITER_B))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateApplicantStatus(
                RECRUITER_B,
                100L,
                new UpdateApplicantStatusRequest(ApplicationStatus.REJECTED)
        )).isInstanceOf(ResourceNotFoundException.class);
    }
}
