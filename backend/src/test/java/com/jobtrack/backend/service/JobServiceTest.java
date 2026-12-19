package com.jobtrack.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jobtrack.backend.dto.JobRequest;
import com.jobtrack.backend.dto.JobResponse;
import com.jobtrack.backend.entity.Job;
import com.jobtrack.backend.entity.JobStatus;
import com.jobtrack.backend.entity.JobType;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.WorkMode;
import com.jobtrack.backend.exception.ResourceConflictException;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.repository.JobApplicationRepository;
import com.jobtrack.backend.repository.JobRepository;
import com.jobtrack.backend.repository.RecruiterRepository;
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
class JobServiceTest {

    private static final Long RECRUITER_A = 1L;
    private static final Long RECRUITER_B = 2L;

    @Mock
    private JobRepository jobRepository;

    @Mock
    private RecruiterRepository recruiterRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @InjectMocks
    private JobService jobService;

    private Recruiter createRecruiter(Long id) {
        Recruiter recruiter = new Recruiter();
        recruiter.setId(id);
        recruiter.setFullName("Priya Nair");
        recruiter.setEmail("priya@stripe.com");
        recruiter.setCompanyName("Stripe");
        recruiter.setDesignation("Technical Recruiter");
        return recruiter;
    }

    private Job createJob(Long id, Recruiter owner, JobStatus status) {
        Job job = new Job();
        job.setId(id);
        job.setRecruiter(owner);
        job.setJobTitle("Backend Engineer");
        job.setCompanyName("Stripe");
        job.setLocation("Bengaluru");
        job.setWorkMode(WorkMode.HYBRID);
        job.setJobType(JobType.FULL_TIME);
        job.setExperienceRequired("2-4 years");
        job.setSalaryRange("₹22L – ₹30L");
        job.setJobDescription("Build reliable Spring Boot APIs.");
        job.setRequiredSkills("Java 21, Spring Boot, MySQL");
        job.setApplicationDeadline(LocalDate.now().plusDays(30));
        job.setStatus(status);
        job.setCreatedAt(LocalDateTime.of(2026, 12, 19, 21, 0));
        job.setUpdatedAt(LocalDateTime.of(2026, 12, 19, 21, 0));
        return job;
    }

    private JobRequest createRequest(JobStatus status) {
        return new JobRequest(
                "  Backend Engineer  ",
                "  Stripe  ",
                "  Bengaluru  ",
                WorkMode.HYBRID,
                JobType.FULL_TIME,
                " 2-4 years ",
                " ",
                " Build reliable Spring Boot APIs. ",
                " Java 21, Spring Boot ",
                LocalDate.now().plusDays(30),
                status
        );
    }

    @Test
    void createJob_defaultsToDraftAndAssignsRecruiter() {
        Recruiter owner = createRecruiter(RECRUITER_A);
        when(recruiterRepository.findById(RECRUITER_A)).thenReturn(Optional.of(owner));
        when(jobRepository.save(any(Job.class))).thenAnswer(inv -> {
            Job saved = inv.getArgument(0);
            assertThat(saved.getRecruiter()).isSameAs(owner);
            assertThat(saved.getStatus()).isEqualTo(JobStatus.DRAFT);
            saved.setId(10L);
            return saved;
        });

        JobResponse response = jobService.createJob(RECRUITER_A, createRequest(null));

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.jobTitle()).isEqualTo("Backend Engineer");
        assertThat(response.salaryRange()).isNull();
        assertThat(response.status()).isEqualTo(JobStatus.DRAFT);
        assertThat(response.recruiterId()).isEqualTo(RECRUITER_A);
    }

    @Test
    void getRecruiterJobs_withoutFilters_scopesToRecruiter() {
        Recruiter owner = createRecruiter(RECRUITER_A);
        when(jobRepository.findByRecruiterIdOrderByCreatedAtDesc(RECRUITER_A))
                .thenReturn(List.of(createJob(1L, owner, JobStatus.DRAFT)));

        List<JobResponse> result = jobService.getRecruiterJobs(RECRUITER_A, null, null);

        assertThat(result).hasSize(1);
        verify(jobRepository).findByRecruiterIdOrderByCreatedAtDesc(RECRUITER_A);
    }

    @Test
    void getRecruiterJobs_withSearchAndStatus_usesSearchQuery() {
        Recruiter owner = createRecruiter(RECRUITER_A);
        when(jobRepository.searchRecruiterJobs(RECRUITER_A, "Java", JobStatus.PUBLISHED))
                .thenReturn(List.of(createJob(1L, owner, JobStatus.PUBLISHED)));

        List<JobResponse> result = jobService.getRecruiterJobs(RECRUITER_A, " Java ", "published");

        assertThat(result).hasSize(1);
        verify(jobRepository).searchRecruiterJobs(RECRUITER_A, "Java", JobStatus.PUBLISHED);
    }

    @Test
    void updateJob_whenOwnedByAnotherRecruiter_throwsNotFound() {
        when(jobRepository.findByIdAndRecruiterId(1L, RECRUITER_B)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> jobService.updateJob(RECRUITER_B, 1L, createRequest(null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteJob_whenOwnedAndNoApplications_deletesEntity() {
        Recruiter owner = createRecruiter(RECRUITER_A);
        Job job = createJob(1L, owner, JobStatus.DRAFT);
        when(jobRepository.findByIdAndRecruiterId(1L, RECRUITER_A)).thenReturn(Optional.of(job));
        when(jobApplicationRepository.existsByJobId(1L)).thenReturn(false);

        jobService.deleteJob(RECRUITER_A, 1L);

        verify(jobRepository).delete(job);
    }

    @Test
    void deleteJob_whenApplicationsExist_throwsResourceConflictAndAdvisesClosing() {
        Recruiter owner = createRecruiter(RECRUITER_A);
        Job job = createJob(1L, owner, JobStatus.PUBLISHED);
        when(jobRepository.findByIdAndRecruiterId(1L, RECRUITER_A)).thenReturn(Optional.of(job));
        when(jobApplicationRepository.existsByJobId(1L)).thenReturn(true);

        assertThatThrownBy(() -> jobService.deleteJob(RECRUITER_A, 1L))
                .isInstanceOf(ResourceConflictException.class)
                .hasMessageContaining("Close the job posting instead");
        verify(jobRepository, org.mockito.Mockito.never()).delete(any(Job.class));
    }

    @Test
    void deleteJob_whenOwnedByAnotherRecruiter_throwsNotFoundWithoutCheckingApplications() {
        when(jobRepository.findByIdAndRecruiterId(1L, RECRUITER_B)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> jobService.deleteJob(RECRUITER_B, 1L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(jobApplicationRepository, org.mockito.Mockito.never()).existsByJobId(any());
        verify(jobRepository, org.mockito.Mockito.never()).delete(any(Job.class));
    }

    @Test
    void publishJob_setsStatusPublished() {
        Recruiter owner = createRecruiter(RECRUITER_A);
        Job job = createJob(1L, owner, JobStatus.DRAFT);
        when(jobRepository.findByIdAndRecruiterId(1L, RECRUITER_A)).thenReturn(Optional.of(job));
        when(jobRepository.save(any(Job.class))).thenAnswer(inv -> inv.getArgument(0));

        JobResponse published = jobService.publishJob(RECRUITER_A, 1L);

        assertThat(published.status()).isEqualTo(JobStatus.PUBLISHED);
    }

    @Test
    void closeJob_setsStatusClosed() {
        Recruiter owner = createRecruiter(RECRUITER_A);
        Job job = createJob(1L, owner, JobStatus.PUBLISHED);
        when(jobRepository.findByIdAndRecruiterId(1L, RECRUITER_A)).thenReturn(Optional.of(job));
        when(jobRepository.save(any(Job.class))).thenAnswer(inv -> inv.getArgument(0));

        JobResponse closed = jobService.closeJob(RECRUITER_A, 1L);

        assertThat(closed.status()).isEqualTo(JobStatus.CLOSED);
    }

    @Test
    void publishJob_whenOwnedByAnotherRecruiter_throwsNotFound() {
        when(jobRepository.findByIdAndRecruiterId(1L, RECRUITER_B)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> jobService.publishJob(RECRUITER_B, 1L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getPublishedJobs_withoutFilters_queriesPublishedOnly() {
        Recruiter owner = createRecruiter(RECRUITER_A);
        when(jobRepository.findByStatusOrderByCreatedAtDesc(JobStatus.PUBLISHED))
                .thenReturn(List.of(createJob(1L, owner, JobStatus.PUBLISHED)));

        List<JobResponse> result = jobService.getPublishedJobs(null, null, null);

        assertThat(result).hasSize(1);
        verify(jobRepository).findByStatusOrderByCreatedAtDesc(JobStatus.PUBLISHED);
    }

    @Test
    void getPublishedJobs_withFilters_callsSearchPublishedJobs() {
        Recruiter owner = createRecruiter(RECRUITER_A);
        when(jobRepository.searchPublishedJobs("Spring", JobType.INTERNSHIP, WorkMode.REMOTE))
                .thenReturn(List.of(createJob(1L, owner, JobStatus.PUBLISHED)));

        List<JobResponse> result =
                jobService.getPublishedJobs(" Spring ", "internship", "Remote");

        assertThat(result).hasSize(1);
        verify(jobRepository).searchPublishedJobs("Spring", JobType.INTERNSHIP, WorkMode.REMOTE);
    }

    @Test
    void getPublishedJobById_whenDraftOrClosed_throwsNotFound() {
        when(jobRepository.findByIdAndStatus(1L, JobStatus.PUBLISHED)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> jobService.getPublishedJobById(1L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
