package com.jobtrack.backend.service;

import com.jobtrack.backend.dto.InterviewRequest;
import com.jobtrack.backend.dto.InterviewResponse;
import com.jobtrack.backend.dto.UpdateInterviewRequest;
import com.jobtrack.backend.dto.UpdateInterviewStatusRequest;
import com.jobtrack.backend.entity.ApplicationStatus;
import com.jobtrack.backend.entity.Interview;
import com.jobtrack.backend.entity.InterviewMode;
import com.jobtrack.backend.entity.InterviewStatus;
import com.jobtrack.backend.entity.JobApplication;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.repository.InterviewRepository;
import com.jobtrack.backend.repository.JobApplicationRepository;
import com.jobtrack.backend.repository.RecruiterRepository;
import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InterviewService {

    private static final Logger log = LoggerFactory.getLogger(InterviewService.class);

    private final InterviewRepository interviewRepository;
    private final JobApplicationRepository applicationRepository;
    private final RecruiterRepository recruiterRepository;
    private final InterviewNotificationService notificationService;

    public InterviewService(
            InterviewRepository interviewRepository,
            JobApplicationRepository applicationRepository,
            RecruiterRepository recruiterRepository,
            InterviewNotificationService notificationService
    ) {
        this.interviewRepository = interviewRepository;
        this.applicationRepository = applicationRepository;
        this.recruiterRepository = recruiterRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public InterviewResponse scheduleInterview(Long recruiterId, InterviewRequest request) {
        validateFutureDateTime(request.interviewDate(), request.interviewTime());
        validateModeDetails(request.interviewMode(), request.meetingLink(), request.location());

        JobApplication application = applicationRepository
                .findByIdAndJobRecruiterId(request.applicationId(), recruiterId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Applicant application not found with id: " + request.applicationId()
                ));

        Recruiter recruiter = recruiterRepository.findById(recruiterId)
                .orElseThrow(() -> new ResourceNotFoundException("Recruiter account not found"));

        Interview interview = new Interview();
        interview.setApplication(application);
        interview.setStudent(application.getStudent());
        interview.setRecruiter(recruiter);
        interview.setJobTitle(application.getJobTitle());
        interview.setCompanyName(application.getCompanyName());
        interview.setInterviewRound(request.interviewRound());
        interview.setInterviewDate(request.interviewDate());
        interview.setInterviewTime(request.interviewTime());
        interview.setInterviewMode(request.interviewMode());
        interview.setMeetingLink(
                request.interviewMode() == InterviewMode.ONLINE
                        ? normalizeBlankToNull(request.meetingLink())
                        : null
        );
        interview.setLocation(
                request.interviewMode() == InterviewMode.OFFLINE
                        ? normalizeBlankToNull(request.location())
                        : null
        );
        interview.setInstructions(normalizeBlankToNull(request.instructions()));
        interview.setStatus(InterviewStatus.SCHEDULED);

        Interview saved = interviewRepository.save(interview);

        // Keep the student's application status aligned when an interview is scheduled
        if (application.getStatus() == ApplicationStatus.APPLIED
                || application.getStatus() == ApplicationStatus.SHORTLISTED) {
            application.setStatus(ApplicationStatus.INTERVIEW);
            applicationRepository.save(application);
        }

        sendNotificationSafely(
                () -> notificationService.sendInterviewScheduled(saved),
                "SCHEDULED",
                saved.getId()
        );

        return InterviewResponse.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public List<InterviewResponse> getRecruiterInterviews(Long recruiterId) {
        return interviewRepository.findByRecruiterId(recruiterId).stream()
                .map(InterviewResponse::fromEntity)
                .toList();
    }

    @Transactional
    public InterviewResponse updateInterview(
            Long recruiterId,
            Long interviewId,
            UpdateInterviewRequest request
    ) {
        Interview existing = findOwnedInterviewOrThrow(recruiterId, interviewId);
        InterviewStatus previousStatus = existing.getStatus();
        validateModeDetails(request.interviewMode(), request.meetingLink(), request.location());

        boolean dateOrTimeChanged = !existing.getInterviewDate().equals(request.interviewDate())
                || !existing.getInterviewTime().equals(request.interviewTime());

        if (dateOrTimeChanged) {
            validateFutureDateTime(request.interviewDate(), request.interviewTime());
        }

        existing.setInterviewRound(request.interviewRound());
        existing.setInterviewDate(request.interviewDate());
        existing.setInterviewTime(request.interviewTime());
        existing.setInterviewMode(request.interviewMode());
        existing.setMeetingLink(
                request.interviewMode() == InterviewMode.ONLINE
                        ? normalizeBlankToNull(request.meetingLink())
                        : null
        );
        existing.setLocation(
                request.interviewMode() == InterviewMode.OFFLINE
                        ? normalizeBlankToNull(request.location())
                        : null
        );
        existing.setInstructions(normalizeBlankToNull(request.instructions()));

        if (request.status() != null) {
            existing.setStatus(request.status());
        } else if (dateOrTimeChanged) {
            existing.setStatus(InterviewStatus.RESCHEDULED);
        }

        Interview saved = interviewRepository.save(existing);

        if (saved.getStatus() == InterviewStatus.CANCELLED
                && previousStatus != InterviewStatus.CANCELLED) {
            sendNotificationSafely(
                    () -> notificationService.sendInterviewCancelled(saved),
                    "CANCELLED",
                    saved.getId()
            );
        } else if (dateOrTimeChanged
                || (saved.getStatus() == InterviewStatus.RESCHEDULED
                && previousStatus != InterviewStatus.RESCHEDULED)) {
            sendNotificationSafely(
                    () -> notificationService.sendInterviewRescheduled(saved),
                    "RESCHEDULED",
                    saved.getId()
            );
        }

        return InterviewResponse.fromEntity(saved);
    }

    @Transactional
    public InterviewResponse cancelInterview(Long recruiterId, Long interviewId) {
        Interview existing = findOwnedInterviewOrThrow(recruiterId, interviewId);
        InterviewStatus previousStatus = existing.getStatus();
        existing.setStatus(InterviewStatus.CANCELLED);
        Interview saved = interviewRepository.save(existing);

        if (previousStatus != InterviewStatus.CANCELLED) {
            sendNotificationSafely(
                    () -> notificationService.sendInterviewCancelled(saved),
                    "CANCELLED",
                    saved.getId()
            );
        }

        return InterviewResponse.fromEntity(saved);
    }

    @Transactional
    public InterviewResponse updateInterviewStatus(
            Long recruiterId,
            Long interviewId,
            UpdateInterviewStatusRequest request
    ) {
        Interview existing = findOwnedInterviewOrThrow(recruiterId, interviewId);
        InterviewStatus previousStatus = existing.getStatus();
        existing.setStatus(request.status());
        Interview saved = interviewRepository.save(existing);

        if (saved.getStatus() == InterviewStatus.CANCELLED
                && previousStatus != InterviewStatus.CANCELLED) {
            sendNotificationSafely(
                    () -> notificationService.sendInterviewCancelled(saved),
                    "CANCELLED",
                    saved.getId()
            );
        } else if (saved.getStatus() == InterviewStatus.RESCHEDULED
                && previousStatus != InterviewStatus.RESCHEDULED) {
            sendNotificationSafely(
                    () -> notificationService.sendInterviewRescheduled(saved),
                    "RESCHEDULED",
                    saved.getId()
            );
        }

        return InterviewResponse.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public List<InterviewResponse> getStudentInterviews(Long studentId) {
        return interviewRepository.findByStudentId(studentId).stream()
                .map(InterviewResponse::fromEntity)
                .toList();
    }

    private Interview findOwnedInterviewOrThrow(Long recruiterId, Long interviewId) {
        return interviewRepository.findByIdAndRecruiterId(interviewId, recruiterId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Interview not found with id: " + interviewId
                ));
    }

    private void validateFutureDateTime(LocalDate date, LocalTime time) {
        LocalDateTime scheduledAt = LocalDateTime.of(date, time);
        if (scheduledAt.isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Interview date and time must be in the future");
        }
    }

    private void validateModeDetails(
            InterviewMode mode,
            String meetingLink,
            String location
    ) {
        if (mode == InterviewMode.ONLINE) {
            String normalizedLink = normalizeBlankToNull(meetingLink);
            if (normalizedLink == null) {
                throw new IllegalArgumentException("Meeting link is required for online interviews");
            }
            if (!isValidHttpUrl(normalizedLink)) {
                throw new IllegalArgumentException(
                        "Meeting link must be a valid http:// or https:// URL"
                );
            }
        }
        if (mode == InterviewMode.OFFLINE && normalizeBlankToNull(location) == null) {
            throw new IllegalArgumentException(
                    "Interview location is required for offline interviews"
            );
        }
    }

    private boolean isValidHttpUrl(String value) {
        try {
            URI uri = URI.create(value);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null || host.isBlank()) {
                return false;
            }
            String lowerScheme = scheme.toLowerCase(Locale.ROOT);
            return lowerScheme.equals("http") || lowerScheme.equals("https");
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private String normalizeBlankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private void sendNotificationSafely(Runnable action, String eventType, Long interviewId) {
        try {
            action.run();
        } catch (Exception ex) {
            // Never allow email delivery errors to fail or roll back a saved interview.
            log.warn("Unexpected error while triggering {} interview email for interviewId={} (reason={})",
                    eventType, interviewId, ex.getClass().getSimpleName());
        }
    }
}
