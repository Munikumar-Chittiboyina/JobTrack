package com.jobtrack.backend.service;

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
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecruiterAnalyticsService {

    private static final int DEFAULT_MONTHS_WINDOW = 6;
    private static final int MIN_MONTHS_WINDOW = 1;
    private static final int MAX_MONTHS_WINDOW = 24;

    private static final List<ApplicationStatus> PRIMARY_APPLICATION_STATUSES = List.of(
            ApplicationStatus.APPLIED,
            ApplicationStatus.SHORTLISTED,
            ApplicationStatus.INTERVIEW,
            ApplicationStatus.SELECTED,
            ApplicationStatus.REJECTED
    );

    private static final List<JobStatus> JOB_STATUS_ORDER = List.of(
            JobStatus.PUBLISHED,
            JobStatus.DRAFT,
            JobStatus.CLOSED
    );

    private static final DateTimeFormatter SHORT_MONTH_FORMATTER =
            DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH);
    private static final DateTimeFormatter MONTH_YEAR_FORMATTER =
            DateTimeFormatter.ofPattern("MMM yy", Locale.ENGLISH);

    private final JobRepository jobRepository;
    private final JobApplicationRepository applicationRepository;
    private final InterviewRepository interviewRepository;

    public RecruiterAnalyticsService(
            JobRepository jobRepository,
            JobApplicationRepository applicationRepository,
            InterviewRepository interviewRepository
    ) {
        this.jobRepository = jobRepository;
        this.applicationRepository = applicationRepository;
        this.interviewRepository = interviewRepository;
    }

    @Transactional(readOnly = true)
    public RecruiterAnalyticsResponse getRecruiterAnalytics(Long recruiterId, Integer monthsParam) {
        int monthsWindow = normalizeMonthsWindow(monthsParam);

        Map<JobStatus, Long> jobCounts = toEnumCountMap(
                JobStatus.class,
                jobRepository.countJobsByStatusForRecruiter(recruiterId)
        );
        long publishedJobs = jobCounts.getOrDefault(JobStatus.PUBLISHED, 0L);
        long draftJobs = jobCounts.getOrDefault(JobStatus.DRAFT, 0L);
        long closedJobs = jobCounts.getOrDefault(JobStatus.CLOSED, 0L);
        long totalJobsPosted = publishedJobs + draftJobs + closedJobs;

        Map<ApplicationStatus, Long> appCounts = toEnumCountMap(
                ApplicationStatus.class,
                applicationRepository.countApplicationsByStatusForRecruiter(recruiterId)
        );
        long totalApplications = appCounts.values().stream().mapToLong(Long::longValue).sum();
        long shortlistedCandidates = appCounts.getOrDefault(ApplicationStatus.SHORTLISTED, 0L);
        long interviewStageCandidates = appCounts.getOrDefault(ApplicationStatus.INTERVIEW, 0L);
        long selectedCandidates = appCounts.getOrDefault(ApplicationStatus.SELECTED, 0L);
        long offerCandidates = appCounts.getOrDefault(ApplicationStatus.OFFER, 0L);
        long rejectedCandidates = appCounts.getOrDefault(ApplicationStatus.REJECTED, 0L);

        Map<InterviewStatus, Long> interviewCounts = toEnumCountMap(
                InterviewStatus.class,
                interviewRepository.countInterviewsByStatusForRecruiter(recruiterId)
        );
        long interviewsScheduled = interviewCounts.getOrDefault(InterviewStatus.SCHEDULED, 0L)
                + interviewCounts.getOrDefault(InterviewStatus.RESCHEDULED, 0L);
        long completedInterviews = interviewCounts.getOrDefault(InterviewStatus.COMPLETED, 0L);
        long cancelledInterviews = interviewCounts.getOrDefault(InterviewStatus.CANCELLED, 0L);

        long reachedShortlistOrBeyond =
                shortlistedCandidates + interviewStageCandidates + selectedCandidates + offerCandidates;
        long reachedInterviewOrBeyond =
                interviewStageCandidates + selectedCandidates + offerCandidates;
        long reachedSelectionOrOffer = selectedCandidates + offerCandidates;

        int shortlistRate = calculatePercentage(reachedShortlistOrBeyond, totalApplications);
        int interviewRate = calculatePercentage(reachedInterviewOrBeyond, totalApplications);
        int selectionRate = calculatePercentage(reachedSelectionOrOffer, totalApplications);

        List<StatusBreakdownItem> applicationStatusBreakdown =
                buildApplicationStatusBreakdown(appCounts, totalApplications);
        List<JobStatusBreakdownItem> jobStatusBreakdown =
                buildJobStatusBreakdown(jobCounts, totalJobsPosted);
        List<MonthlyTrendItem> monthlyApplicationTrends =
                buildMonthlyTrends(recruiterId, monthsWindow, YearMonth.now());
        List<JobPostingStatItem> jobPostingStats =
                buildJobPostingStats(jobRepository.findJobPostingStatsForRecruiter(recruiterId));

        return new RecruiterAnalyticsResponse(
                monthsWindow,
                totalJobsPosted,
                publishedJobs,
                draftJobs,
                closedJobs,
                totalApplications,
                shortlistedCandidates,
                selectedCandidates,
                rejectedCandidates,
                interviewsScheduled,
                completedInterviews,
                cancelledInterviews,
                shortlistRate,
                interviewRate,
                selectionRate,
                applicationStatusBreakdown,
                monthlyApplicationTrends,
                jobStatusBreakdown,
                jobPostingStats
        );
    }

    int normalizeMonthsWindow(Integer monthsParam) {
        if (monthsParam == null) {
            return DEFAULT_MONTHS_WINDOW;
        }
        if (monthsParam < MIN_MONTHS_WINDOW || monthsParam > MAX_MONTHS_WINDOW) {
            throw new IllegalArgumentException(
                    "months must be between " + MIN_MONTHS_WINDOW + " and " + MAX_MONTHS_WINDOW
            );
        }
        return monthsParam;
    }

    private List<StatusBreakdownItem> buildApplicationStatusBreakdown(
            Map<ApplicationStatus, Long> counts,
            long totalApplications
    ) {
        List<StatusBreakdownItem> items = new ArrayList<>();
        for (ApplicationStatus status : PRIMARY_APPLICATION_STATUSES) {
            long count = counts.getOrDefault(status, 0L);
            items.add(new StatusBreakdownItem(
                    status,
                    count,
                    calculatePercentage(count, totalApplications)
            ));
        }
        for (ApplicationStatus status : ApplicationStatus.values()) {
            if (PRIMARY_APPLICATION_STATUSES.contains(status)) {
                continue;
            }
            long count = counts.getOrDefault(status, 0L);
            if (count > 0) {
                items.add(new StatusBreakdownItem(
                        status,
                        count,
                        calculatePercentage(count, totalApplications)
                ));
            }
        }
        return items;
    }

    private List<JobStatusBreakdownItem> buildJobStatusBreakdown(
            Map<JobStatus, Long> counts,
            long totalJobs
    ) {
        List<JobStatusBreakdownItem> items = new ArrayList<>();
        for (JobStatus status : JOB_STATUS_ORDER) {
            long count = counts.getOrDefault(status, 0L);
            items.add(new JobStatusBreakdownItem(
                    status,
                    count,
                    calculatePercentage(count, totalJobs)
            ));
        }
        return items;
    }

    List<MonthlyTrendItem> buildMonthlyTrends(
            Long recruiterId,
            int monthsWindow,
            YearMonth currentMonth
    ) {
        YearMonth startMonth = currentMonth.minusMonths(monthsWindow - 1L);
        LocalDate startDate = startMonth.atDay(1);
        DateTimeFormatter labelFormatter =
                monthsWindow > 6 ? MONTH_YEAR_FORMATTER : SHORT_MONTH_FORMATTER;

        Map<YearMonth, MutableMonthBucket> buckets = new LinkedHashMap<>();
        for (int i = 0; i < monthsWindow; i++) {
            YearMonth month = startMonth.plusMonths(i);
            buckets.put(month, new MutableMonthBucket(month.toString(), month.format(labelFormatter)));
        }

        List<Object[]> rows = applicationRepository.findApplicationTrendRowsForRecruiter(recruiterId, startDate);
        for (Object[] row : rows) {
            if (row == null || row.length < 2 || row[0] == null) {
                continue;
            }
            LocalDate appliedDate = (LocalDate) row[0];
            ApplicationStatus status = (ApplicationStatus) row[1];
            MutableMonthBucket bucket = buckets.get(YearMonth.from(appliedDate));
            if (bucket == null) {
                continue;
            }
            bucket.totalApplications += 1;
            if (isShortlistedOrFurther(status)) {
                bucket.shortlistedOrFurther += 1;
            }
            if (status == ApplicationStatus.SELECTED || status == ApplicationStatus.OFFER) {
                bucket.selected += 1;
            }
        }

        return buckets.values().stream()
                .map(bucket -> new MonthlyTrendItem(
                        bucket.monthKey,
                        bucket.label,
                        bucket.totalApplications,
                        bucket.shortlistedOrFurther,
                        bucket.selected
                ))
                .toList();
    }

    private List<JobPostingStatItem> buildJobPostingStats(List<Object[]> rows) {
        List<JobPostingStatItem> items = new ArrayList<>();
        for (Object[] row : rows) {
            if (row == null || row.length < 4) {
                continue;
            }
            Long jobId = ((Number) row[0]).longValue();
            String jobTitle = String.valueOf(row[1]);
            JobStatus status = (JobStatus) row[2];
            long applicantCount = row[3] != null ? ((Number) row[3]).longValue() : 0L;
            items.add(new JobPostingStatItem(jobId, jobTitle, status, applicantCount));
        }
        return items;
    }

    private boolean isShortlistedOrFurther(ApplicationStatus status) {
        return status == ApplicationStatus.SHORTLISTED
                || status == ApplicationStatus.INTERVIEW
                || status == ApplicationStatus.SELECTED
                || status == ApplicationStatus.OFFER;
    }

    private <E extends Enum<E>> Map<E, Long> toEnumCountMap(Class<E> enumType, List<Object[]> rows) {
        Map<E, Long> result = new EnumMap<>(enumType);
        for (Object[] row : rows) {
            if (row == null || row.length < 2 || row[0] == null) {
                continue;
            }
            E key = enumType.cast(row[0]);
            long count = row[1] != null ? ((Number) row[1]).longValue() : 0L;
            result.put(key, count);
        }
        return result;
    }

    private int calculatePercentage(long part, long total) {
        if (total <= 0) {
            return 0;
        }
        return (int) Math.round((part * 100.0) / total);
    }

    private static final class MutableMonthBucket {
        private final String monthKey;
        private final String label;
        private long totalApplications;
        private long shortlistedOrFurther;
        private long selected;

        private MutableMonthBucket(String monthKey, String label) {
            this.monthKey = monthKey;
            this.label = label;
        }
    }
}
