package com.jobtrack.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jobtrack.backend.dto.RecruiterAnalyticsResponse;
import com.jobtrack.backend.dto.RecruiterAnalyticsResponse.JobPostingStatItem;
import com.jobtrack.backend.dto.RecruiterAnalyticsResponse.JobStatusBreakdownItem;
import com.jobtrack.backend.dto.RecruiterAnalyticsResponse.MonthlyTrendItem;
import com.jobtrack.backend.dto.RecruiterAnalyticsResponse.StatusBreakdownItem;
import com.jobtrack.backend.entity.ApplicationStatus;
import com.jobtrack.backend.entity.InterviewStatus;
import com.jobtrack.backend.entity.JobStatus;
import com.jobtrack.backend.repository.InterviewRepository;
import com.jobtrack.backend.repository.JobApplicationRepository;
import com.jobtrack.backend.repository.JobRepository;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RecruiterAnalyticsServiceTest {

    private static final Long RECRUITER_ID = 42L;

    @Mock
    private JobRepository jobRepository;

    @Mock
    private JobApplicationRepository applicationRepository;

    @Mock
    private InterviewRepository interviewRepository;

    @InjectMocks
    private RecruiterAnalyticsService analyticsService;

    @Test
    void getRecruiterAnalytics_computesCountsRatesBreakdownsAndScopesByRecruiter() {
        YearMonth currentMonth = YearMonth.now();
        YearMonth prevMonth = currentMonth.minusMonths(2);

        when(jobRepository.countJobsByStatusForRecruiter(RECRUITER_ID)).thenReturn(List.of(
                new Object[]{JobStatus.PUBLISHED, 3L},
                new Object[]{JobStatus.DRAFT, 1L},
                new Object[]{JobStatus.CLOSED, 1L}
        ));

        when(applicationRepository.countApplicationsByStatusForRecruiter(RECRUITER_ID)).thenReturn(List.of(
                new Object[]{ApplicationStatus.APPLIED, 4L},
                new Object[]{ApplicationStatus.SHORTLISTED, 2L},
                new Object[]{ApplicationStatus.INTERVIEW, 2L},
                new Object[]{ApplicationStatus.SELECTED, 1L},
                new Object[]{ApplicationStatus.REJECTED, 1L}
        ));

        when(interviewRepository.countInterviewsByStatusForRecruiter(RECRUITER_ID)).thenReturn(List.of(
                new Object[]{InterviewStatus.SCHEDULED, 2L},
                new Object[]{InterviewStatus.RESCHEDULED, 1L},
                new Object[]{InterviewStatus.COMPLETED, 4L},
                new Object[]{InterviewStatus.CANCELLED, 1L}
        ));

        when(applicationRepository.findApplicationTrendRowsForRecruiter(eq(RECRUITER_ID), any(LocalDate.class)))
                .thenReturn(List.of(
                        new Object[]{currentMonth.atDay(3), ApplicationStatus.SELECTED},
                        new Object[]{currentMonth.atDay(5), ApplicationStatus.SHORTLISTED},
                        new Object[]{currentMonth.atDay(7), ApplicationStatus.APPLIED},
                        new Object[]{prevMonth.atDay(12), ApplicationStatus.INTERVIEW}
                ));

        when(jobRepository.findJobPostingStatsForRecruiter(RECRUITER_ID)).thenReturn(List.of(
                new Object[]{101L, "Backend Engineer", JobStatus.PUBLISHED, 6L},
                new Object[]{102L, "Frontend Engineer", JobStatus.DRAFT, 0L}
        ));

        RecruiterAnalyticsResponse response = analyticsService.getRecruiterAnalytics(RECRUITER_ID, 6);

        assertThat(response.monthsWindow()).isEqualTo(6);
        assertThat(response.totalJobsPosted()).isEqualTo(5L);
        assertThat(response.publishedJobs()).isEqualTo(3L);
        assertThat(response.draftJobs()).isEqualTo(1L);
        assertThat(response.closedJobs()).isEqualTo(1L);

        assertThat(response.totalApplications()).isEqualTo(10L);
        assertThat(response.shortlistedCandidates()).isEqualTo(2L);
        assertThat(response.selectedCandidates()).isEqualTo(1L);
        assertThat(response.rejectedCandidates()).isEqualTo(1L);

        assertThat(response.interviewsScheduled()).isEqualTo(3L);
        assertThat(response.completedInterviews()).isEqualTo(4L);
        assertThat(response.cancelledInterviews()).isEqualTo(1L);

        // Shortlisted (2) + Interview (2) + Selected (1) = 5 / 10 = 50%
        assertThat(response.shortlistRate()).isEqualTo(50);
        // Interview (2) + Selected (1) = 3 / 10 = 30%
        assertThat(response.interviewRate()).isEqualTo(30);
        // Selected (1) = 1 / 10 = 10%
        assertThat(response.selectionRate()).isEqualTo(10);

        assertThat(response.applicationStatusBreakdown())
                .extracting(StatusBreakdownItem::status, StatusBreakdownItem::count, StatusBreakdownItem::percentage)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(ApplicationStatus.APPLIED, 4L, 40),
                        org.assertj.core.groups.Tuple.tuple(ApplicationStatus.SHORTLISTED, 2L, 20),
                        org.assertj.core.groups.Tuple.tuple(ApplicationStatus.INTERVIEW, 2L, 20),
                        org.assertj.core.groups.Tuple.tuple(ApplicationStatus.SELECTED, 1L, 10),
                        org.assertj.core.groups.Tuple.tuple(ApplicationStatus.REJECTED, 1L, 10)
                );

        assertThat(response.jobStatusBreakdown())
                .extracting(JobStatusBreakdownItem::status, JobStatusBreakdownItem::count, JobStatusBreakdownItem::percentage)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(JobStatus.PUBLISHED, 3L, 60),
                        org.assertj.core.groups.Tuple.tuple(JobStatus.DRAFT, 1L, 20),
                        org.assertj.core.groups.Tuple.tuple(JobStatus.CLOSED, 1L, 20)
                );

        assertThat(response.monthlyApplicationTrends()).hasSize(6);
        MonthlyTrendItem currentBucket = response.monthlyApplicationTrends().getLast();
        assertThat(currentBucket.monthKey()).isEqualTo(currentMonth.toString());
        assertThat(currentBucket.totalApplications()).isEqualTo(3L);
        assertThat(currentBucket.shortlistedOrFurther()).isEqualTo(2L);
        assertThat(currentBucket.selected()).isEqualTo(1L);

        assertThat(response.jobPostingStats())
                .extracting(JobPostingStatItem::jobId, JobPostingStatItem::jobTitle, JobPostingStatItem::applicantCount)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(101L, "Backend Engineer", 6L),
                        org.assertj.core.groups.Tuple.tuple(102L, "Frontend Engineer", 0L)
                );

        verify(jobRepository).countJobsByStatusForRecruiter(RECRUITER_ID);
        verify(jobRepository).findJobPostingStatsForRecruiter(RECRUITER_ID);
        verify(applicationRepository).countApplicationsByStatusForRecruiter(RECRUITER_ID);
        verify(applicationRepository).findApplicationTrendRowsForRecruiter(
                eq(RECRUITER_ID),
                eq(currentMonth.minusMonths(5).atDay(1))
        );
        verify(interviewRepository).countInterviewsByStatusForRecruiter(RECRUITER_ID);
    }

    @Test
    void getRecruiterAnalytics_whenNoData_returnsZeroesAndContiguousEmptyMonths() {
        when(jobRepository.countJobsByStatusForRecruiter(RECRUITER_ID)).thenReturn(List.of());
        when(applicationRepository.countApplicationsByStatusForRecruiter(RECRUITER_ID)).thenReturn(List.of());
        when(interviewRepository.countInterviewsByStatusForRecruiter(RECRUITER_ID)).thenReturn(List.of());
        when(applicationRepository.findApplicationTrendRowsForRecruiter(eq(RECRUITER_ID), any(LocalDate.class)))
                .thenReturn(List.of());
        when(jobRepository.findJobPostingStatsForRecruiter(RECRUITER_ID)).thenReturn(List.of());

        RecruiterAnalyticsResponse response = analyticsService.getRecruiterAnalytics(RECRUITER_ID, null);

        assertThat(response.monthsWindow()).isEqualTo(6);
        assertThat(response.totalJobsPosted()).isZero();
        assertThat(response.totalApplications()).isZero();
        assertThat(response.interviewsScheduled()).isZero();
        assertThat(response.shortlistRate()).isZero();
        assertThat(response.interviewRate()).isZero();
        assertThat(response.selectionRate()).isZero();
        assertThat(response.monthlyApplicationTrends())
                .hasSize(6)
                .allSatisfy(item -> {
                    assertThat(item.totalApplications()).isZero();
                    assertThat(item.shortlistedOrFurther()).isZero();
                    assertThat(item.selected()).isZero();
                });
        assertThat(response.jobPostingStats()).isEmpty();
    }

    @Test
    void getRecruiterAnalytics_rejectsInvalidMonthsWindow() {
        assertThatThrownBy(() -> analyticsService.getRecruiterAnalytics(RECRUITER_ID, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("between 1 and 24");

        assertThatThrownBy(() -> analyticsService.getRecruiterAnalytics(RECRUITER_ID, 25))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("between 1 and 24");
    }

    @Test
    void buildMonthlyTrends_withTwelveMonths_includesMonthYearLabelsAndEmptyGaps() {
        YearMonth anchor = YearMonth.of(2026, 12);
        when(applicationRepository.findApplicationTrendRowsForRecruiter(
                RECRUITER_ID,
                YearMonth.of(2026, 1).atDay(1)
        )).thenReturn(List.<Object[]>of(
                new Object[]{LocalDate.of(2026, 1, 15), ApplicationStatus.APPLIED}
        ));

        List<MonthlyTrendItem> trends = analyticsService.buildMonthlyTrends(RECRUITER_ID, 12, anchor);

        assertThat(trends).hasSize(12);
        assertThat(trends.getFirst().monthKey()).isEqualTo("2026-01");
        assertThat(trends.getFirst().label()).isEqualTo("Jan 26");
        assertThat(trends.getFirst().totalApplications()).isEqualTo(1L);
        assertThat(trends.getLast().monthKey()).isEqualTo("2026-12");
        assertThat(trends.getLast().label()).isEqualTo("Dec 26");
        assertThat(trends.getLast().totalApplications()).isZero();
    }
}
