package com.jobtrack.backend.dto;

import com.jobtrack.backend.entity.ApplicationStatus;
import com.jobtrack.backend.entity.JobStatus;
import java.util.List;

public record RecruiterAnalyticsResponse(
        int monthsWindow,
        long totalJobsPosted,
        long publishedJobs,
        long draftJobs,
        long closedJobs,
        long totalApplications,
        long shortlistedCandidates,
        long selectedCandidates,
        long rejectedCandidates,
        long interviewsScheduled,
        long completedInterviews,
        long cancelledInterviews,
        int shortlistRate,
        int interviewRate,
        int selectionRate,
        List<StatusBreakdownItem> applicationStatusBreakdown,
        List<MonthlyTrendItem> monthlyApplicationTrends,
        List<JobStatusBreakdownItem> jobStatusBreakdown,
        List<JobPostingStatItem> jobPostingStats
) {

    public record StatusBreakdownItem(
            ApplicationStatus status,
            long count,
            int percentage
    ) {
    }

    public record MonthlyTrendItem(
            String monthKey,
            String label,
            long totalApplications,
            long shortlistedOrFurther,
            long selected
    ) {
    }

    public record JobStatusBreakdownItem(
            JobStatus status,
            long count,
            int percentage
    ) {
    }

    public record JobPostingStatItem(
            Long jobId,
            String jobTitle,
            JobStatus status,
            long applicantCount
    ) {
    }
}
