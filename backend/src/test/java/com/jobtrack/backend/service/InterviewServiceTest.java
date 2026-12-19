package com.jobtrack.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jobtrack.backend.dto.InterviewRequest;
import com.jobtrack.backend.dto.InterviewResponse;
import com.jobtrack.backend.dto.UpdateInterviewRequest;
import com.jobtrack.backend.dto.UpdateInterviewStatusRequest;
import com.jobtrack.backend.entity.ApplicationStatus;
import com.jobtrack.backend.entity.Interview;
import com.jobtrack.backend.entity.InterviewMode;
import com.jobtrack.backend.entity.InterviewRound;
import com.jobtrack.backend.entity.InterviewStatus;
import com.jobtrack.backend.entity.Job;
import com.jobtrack.backend.entity.JobApplication;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.repository.InterviewRepository;
import com.jobtrack.backend.repository.JobApplicationRepository;
import com.jobtrack.backend.repository.RecruiterRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class InterviewServiceTest {

    private static final Long RECRUITER_A = 1L;
    private static final Long RECRUITER_B = 2L;
    private static final Long STUDENT_ID = 10L;

    @Mock
    private InterviewRepository interviewRepository;

    @Mock
    private JobApplicationRepository applicationRepository;

    @Mock
    private RecruiterRepository recruiterRepository;

    @Mock
    private InterviewNotificationService notificationService;

    @InjectMocks
    private InterviewService interviewService;

    private Recruiter recruiter(Long id) {
        Recruiter r = new Recruiter();
        r.setId(id);
        r.setFullName("Priya Nair");
        return r;
    }

    private Student student() {
        Student s = new Student();
        s.setId(STUDENT_ID);
        s.setFullName("Aarav Sharma");
        s.setEmail("aarav@example.com");
        return s;
    }

    private JobApplication application(Long appId, Recruiter owner, ApplicationStatus status) {
        Job job = new Job();
        job.setId(5L);
        job.setRecruiter(owner);

        JobApplication app = new JobApplication();
        app.setId(appId);
        app.setJob(job);
        app.setStudent(student());
        app.setJobTitle("Backend Engineer");
        app.setCompanyName("Stripe");
        app.setStatus(status);
        return app;
    }

    private Interview existingInterview(Long id, Recruiter owner) {
        Interview interview = new Interview();
        interview.setId(id);
        interview.setApplication(application(100L, owner, ApplicationStatus.INTERVIEW));
        interview.setStudent(student());
        interview.setRecruiter(owner);
        interview.setJobTitle("Backend Engineer");
        interview.setCompanyName("Stripe");
        interview.setInterviewRound(InterviewRound.TECHNICAL);
        interview.setInterviewDate(LocalDate.now().plusDays(3));
        interview.setInterviewTime(LocalTime.of(10, 30));
        interview.setInterviewMode(InterviewMode.ONLINE);
        interview.setMeetingLink("https://meet.example.com/room-1");
        interview.setStatus(InterviewStatus.SCHEDULED);
        return interview;
    }

    @Test
    void scheduleInterview_linksEntitiesAndUpdatesApplicationStatus() {
        Recruiter owner = recruiter(RECRUITER_A);
        JobApplication app = application(100L, owner, ApplicationStatus.SHORTLISTED);
        when(applicationRepository.findByIdAndJobRecruiterId(100L, RECRUITER_A))
                .thenReturn(Optional.of(app));
        when(recruiterRepository.findById(RECRUITER_A)).thenReturn(Optional.of(owner));
        when(interviewRepository.save(any(Interview.class))).thenAnswer(inv -> {
            Interview saved = inv.getArgument(0);
            saved.setId(50L);
            return saved;
        });

        InterviewRequest request = new InterviewRequest(
                100L,
                InterviewRound.TECHNICAL,
                LocalDate.now().plusDays(5),
                LocalTime.of(14, 0),
                InterviewMode.ONLINE,
                "https://meet.example.com/abc",
                null,
                "Bring system design notes."
        );

        InterviewResponse response = interviewService.scheduleInterview(RECRUITER_A, request);

        assertThat(response.id()).isEqualTo(50L);
        assertThat(response.status()).isEqualTo(InterviewStatus.SCHEDULED);
        assertThat(response.studentId()).isEqualTo(STUDENT_ID);
        assertThat(response.jobTitle()).isEqualTo("Backend Engineer");
        assertThat(app.getStatus()).isEqualTo(ApplicationStatus.INTERVIEW);
        verify(applicationRepository).save(app);
        verify(notificationService).sendInterviewScheduled(any(Interview.class));
    }

    @Test
    void scheduleInterview_rejectsPastDateTime() {
        InterviewRequest past = new InterviewRequest(
                100L,
                InterviewRound.HR,
                LocalDate.now().minusDays(1),
                LocalTime.of(9, 0),
                InterviewMode.ONLINE,
                "https://meet.example.com/abc",
                null,
                null
        );

        assertThatThrownBy(() -> interviewService.scheduleInterview(RECRUITER_A, past))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("future");
    }

    @Test
    void scheduleInterview_requiresMeetingLinkForOnlineAndLocationForOffline() {
        InterviewRequest missingLink = new InterviewRequest(
                100L, InterviewRound.TECHNICAL, LocalDate.now().plusDays(2),
                LocalTime.of(11, 0), InterviewMode.ONLINE, " ", null, null
        );
        InterviewRequest missingLocation = new InterviewRequest(
                100L, InterviewRound.MANAGERIAL, LocalDate.now().plusDays(2),
                LocalTime.of(11, 0), InterviewMode.OFFLINE, null, "", null
        );

        assertThatThrownBy(() -> interviewService.scheduleInterview(RECRUITER_A, missingLink))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Meeting link");
        assertThatThrownBy(() -> interviewService.scheduleInterview(RECRUITER_A, missingLocation))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("location");
    }

    @Test
    void scheduleInterview_rejectsUnsafeOrInvalidMeetingLinkSchemes() {
        for (String unsafeLink : new String[]{
                "javascript:alert(1)",
                "JAVASCRIPT:alert(1)",
                "data:text/html,<script>alert(1)</script>",
                "vbscript:msgbox(1)",
                "file:///etc/passwd",
                "ftp://example.com/room",
                "meet.example.com/room",
                "https://",
                "http:///only-path"
        }) {
            InterviewRequest badRequest = new InterviewRequest(
                    100L, InterviewRound.TECHNICAL, LocalDate.now().plusDays(2),
                    LocalTime.of(11, 0), InterviewMode.ONLINE, unsafeLink, null, null
            );
            assertThatThrownBy(() -> interviewService.scheduleInterview(RECRUITER_A, badRequest))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("http:// or https://");
        }
    }

    @Test
    void updateInterview_rejectsUnsafeMeetingLinkScheme() {
        Recruiter owner = recruiter(RECRUITER_A);
        Interview existing = existingInterview(50L, owner);
        when(interviewRepository.findByIdAndRecruiterId(50L, RECRUITER_A))
                .thenReturn(Optional.of(existing));

        UpdateInterviewRequest badUpdate = new UpdateInterviewRequest(
                InterviewRound.TECHNICAL,
                LocalDate.now().plusDays(3),
                LocalTime.of(10, 30),
                InterviewMode.ONLINE,
                "javascript:alert(1)",
                null,
                null,
                null
        );

        assertThatThrownBy(() -> interviewService.updateInterview(RECRUITER_A, 50L, badUpdate))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("http:// or https://");
        verify(interviewRepository, never()).save(any(Interview.class));
    }

    @Test
    void scheduleInterview_acceptsValidHttpAndHttpsMeetingLinks() {
        Recruiter owner = recruiter(RECRUITER_A);
        JobApplication app = application(100L, owner, ApplicationStatus.APPLIED);
        when(applicationRepository.findByIdAndJobRecruiterId(100L, RECRUITER_A))
                .thenReturn(Optional.of(app));
        when(recruiterRepository.findById(RECRUITER_A)).thenReturn(Optional.of(owner));
        when(interviewRepository.save(any(Interview.class))).thenAnswer(inv -> {
            Interview saved = inv.getArgument(0);
            saved.setId(88L);
            return saved;
        });

        InterviewRequest httpRequest = new InterviewRequest(
                100L, InterviewRound.HR, LocalDate.now().plusDays(2),
                LocalTime.of(11, 0), InterviewMode.ONLINE, "http://meet.local/room-1", null, null
        );
        InterviewResponse response = interviewService.scheduleInterview(RECRUITER_A, httpRequest);
        assertThat(response.meetingLink()).isEqualTo("http://meet.local/room-1");
    }

    @Test
    void scheduleInterview_forAnotherRecruitersApplicant_throwsNotFound() {
        when(applicationRepository.findByIdAndJobRecruiterId(100L, RECRUITER_B))
                .thenReturn(Optional.empty());

        InterviewRequest request = new InterviewRequest(
                100L, InterviewRound.FINAL, LocalDate.now().plusDays(4),
                LocalTime.of(15, 0), InterviewMode.OFFLINE, null, "Bengaluru Office", null
        );

        assertThatThrownBy(() -> interviewService.scheduleInterview(RECRUITER_B, request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateInterview_whenDateChanged_setsRescheduledStatus() {
        Recruiter owner = recruiter(RECRUITER_A);
        Interview existing = existingInterview(50L, owner);
        when(interviewRepository.findByIdAndRecruiterId(50L, RECRUITER_A))
                .thenReturn(Optional.of(existing));
        when(interviewRepository.save(any(Interview.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateInterviewRequest request = new UpdateInterviewRequest(
                InterviewRound.MANAGERIAL,
                LocalDate.now().plusDays(7),
                LocalTime.of(16, 0),
                InterviewMode.OFFLINE,
                null,
                "Stripe HQ, Bengaluru",
                "Bring ID card",
                null
        );

        InterviewResponse updated = interviewService.updateInterview(RECRUITER_A, 50L, request);

        assertThat(updated.status()).isEqualTo(InterviewStatus.RESCHEDULED);
        assertThat(updated.interviewMode()).isEqualTo(InterviewMode.OFFLINE);
        assertThat(updated.meetingLink()).isNull();
        assertThat(updated.location()).isEqualTo("Stripe HQ, Bengaluru");
        verify(notificationService).sendInterviewRescheduled(existing);
    }

    @Test
    void cancelInterview_setsCancelledStatus() {
        Recruiter owner = recruiter(RECRUITER_A);
        Interview existing = existingInterview(50L, owner);
        when(interviewRepository.findByIdAndRecruiterId(50L, RECRUITER_A))
                .thenReturn(Optional.of(existing));
        when(interviewRepository.save(any(Interview.class))).thenAnswer(inv -> inv.getArgument(0));

        InterviewResponse cancelled = interviewService.cancelInterview(RECRUITER_A, 50L);

        assertThat(cancelled.status()).isEqualTo(InterviewStatus.CANCELLED);
        verify(notificationService).sendInterviewCancelled(existing);
    }

    @Test
    void cancelInterview_whenAlreadyCancelled_doesNotSendDuplicateEmail() {
        Recruiter owner = recruiter(RECRUITER_A);
        Interview existing = existingInterview(50L, owner);
        existing.setStatus(InterviewStatus.CANCELLED);
        when(interviewRepository.findByIdAndRecruiterId(50L, RECRUITER_A))
                .thenReturn(Optional.of(existing));
        when(interviewRepository.save(any(Interview.class))).thenAnswer(inv -> inv.getArgument(0));

        InterviewResponse cancelled = interviewService.cancelInterview(RECRUITER_A, 50L);

        assertThat(cancelled.status()).isEqualTo(InterviewStatus.CANCELLED);
        verify(notificationService, never()).sendInterviewCancelled(any(Interview.class));
    }

    @Test
    void scheduleInterview_whenEmailNotificationThrows_stillReturnsSavedInterview() {
        Recruiter owner = recruiter(RECRUITER_A);
        JobApplication app = application(100L, owner, ApplicationStatus.APPLIED);
        when(applicationRepository.findByIdAndJobRecruiterId(100L, RECRUITER_A))
                .thenReturn(Optional.of(app));
        when(recruiterRepository.findById(RECRUITER_A)).thenReturn(Optional.of(owner));
        when(interviewRepository.save(any(Interview.class))).thenAnswer(inv -> {
            Interview saved = inv.getArgument(0);
            saved.setId(77L);
            return saved;
        });
        doThrow(new RuntimeException("Simulated SMTP outage"))
                .when(notificationService).sendInterviewScheduled(any(Interview.class));

        InterviewRequest request = new InterviewRequest(
                100L,
                InterviewRound.HR,
                LocalDate.now().plusDays(4),
                LocalTime.of(11, 30),
                InterviewMode.ONLINE,
                "https://meet.example.com/hr-77",
                null,
                "Introductory call."
        );

        InterviewResponse response = interviewService.scheduleInterview(RECRUITER_A, request);

        assertThat(response.id()).isEqualTo(77L);
        assertThat(response.status()).isEqualTo(InterviewStatus.SCHEDULED);
        verify(notificationService).sendInterviewScheduled(any(Interview.class));
    }

    @Test
    void updateInterviewStatus_toCancelledOrRescheduled_triggersAppropriateEmail() {
        Recruiter owner = recruiter(RECRUITER_A);
        Interview existing = existingInterview(50L, owner);
        when(interviewRepository.findByIdAndRecruiterId(50L, RECRUITER_A))
                .thenReturn(Optional.of(existing));
        when(interviewRepository.save(any(Interview.class))).thenAnswer(inv -> inv.getArgument(0));

        interviewService.updateInterviewStatus(
                RECRUITER_A,
                50L,
                new UpdateInterviewStatusRequest(InterviewStatus.RESCHEDULED)
        );
        verify(notificationService).sendInterviewRescheduled(existing);

        interviewService.updateInterviewStatus(
                RECRUITER_A,
                50L,
                new UpdateInterviewStatusRequest(InterviewStatus.CANCELLED)
        );
        verify(notificationService).sendInterviewCancelled(existing);
    }

    @Test
    void updateInterviewStatus_updatesStatusForOwner() {
        Recruiter owner = recruiter(RECRUITER_A);
        Interview existing = existingInterview(50L, owner);
        when(interviewRepository.findByIdAndRecruiterId(50L, RECRUITER_A))
                .thenReturn(Optional.of(existing));
        when(interviewRepository.save(any(Interview.class))).thenAnswer(inv -> inv.getArgument(0));

        InterviewResponse updated = interviewService.updateInterviewStatus(
                RECRUITER_A,
                50L,
                new UpdateInterviewStatusRequest(InterviewStatus.COMPLETED)
        );

        assertThat(updated.status()).isEqualTo(InterviewStatus.COMPLETED);
    }

    @Test
    void cancelInterview_whenNotOwned_throwsNotFound() {
        when(interviewRepository.findByIdAndRecruiterId(50L, RECRUITER_B))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> interviewService.cancelInterview(RECRUITER_B, 50L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getStudentInterviews_returnsStudentScopedList() {
        when(interviewRepository.findByStudentId(STUDENT_ID))
                .thenReturn(List.of(existingInterview(50L, recruiter(RECRUITER_A))));

        List<InterviewResponse> list = interviewService.getStudentInterviews(STUDENT_ID);

        assertThat(list).hasSize(1);
        assertThat(list.getFirst().companyName()).isEqualTo("Stripe");
        verify(interviewRepository).findByStudentId(STUDENT_ID);
    }
}
