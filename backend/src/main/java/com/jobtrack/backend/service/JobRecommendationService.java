package com.jobtrack.backend.service;

import com.jobtrack.backend.dto.JobResponse;
import com.jobtrack.backend.dto.RecommendedJobResponse;
import com.jobtrack.backend.dto.StudentResponse;
import com.jobtrack.backend.entity.Job;
import com.jobtrack.backend.entity.JobStatus;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.entity.WorkMode;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.repository.JobRepository;
import com.jobtrack.backend.repository.StudentRepository;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobRecommendationService {

    private static final int MAX_SKILL_POINTS = 60;
    private static final int MAX_SKILL_FALLBACK_POINTS = 30;
    private static final int MAX_ROLE_POINTS = 25;
    private static final int MAX_LOCATION_POINTS = 15;

    private static final Set<String> STOP_WORDS = Set.of(
            "a", "an", "and", "at", "by", "for", "in", "of", "on", "or", "the", "to", "with"
    );

    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9+#]+");

    private final StudentRepository studentRepository;
    private final JobRepository jobRepository;

    public JobRecommendationService(
            StudentRepository studentRepository,
            JobRepository jobRepository
    ) {
        this.studentRepository = studentRepository;
        this.jobRepository = jobRepository;
    }

    @Transactional(readOnly = true)
    public List<RecommendedJobResponse> getRecommendedJobs(Long studentId) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student account not found"));

        List<String> studentSkills = StudentResponse.parseSkills(student.getSkills());
        String targetRole = normalizeBlankToNull(student.getTargetRole());
        String preferredLocation = normalizeBlankToNull(student.getPreferredLocation());

        // Never return generic/unpersonalized recommendations when profile preferences are empty
        if (studentSkills.isEmpty() && targetRole == null && preferredLocation == null) {
            return List.of();
        }

        List<Job> publishedJobs = jobRepository.findByStatusOrderByCreatedAtDesc(JobStatus.PUBLISHED);
        List<RecommendedJobResponse> results = new ArrayList<>();

        for (Job job : publishedJobs) {
            RecommendedJobResponse scored = scoreJob(job, studentSkills, targetRole, preferredLocation);
            if (scored.matchScore() > 0) {
                results.add(scored);
            }
        }

        results.sort(
                Comparator.comparingInt(RecommendedJobResponse::matchScore).reversed()
                        .thenComparing(
                                r -> r.job().createdAt(),
                                Comparator.nullsLast(Comparator.reverseOrder())
                        )
        );
        return results;
    }

    private RecommendedJobResponse scoreJob(
            Job job,
            List<String> studentSkills,
            String targetRole,
            String preferredLocation
    ) {
        int score = 0;
        List<String> matchedSkills = new ArrayList<>();
        List<String> reasons = new ArrayList<>();

        // 1. Skill match (up to 60 pts; up to 30 pts when job omits requiredSkills)
        if (!studentSkills.isEmpty()) {
            List<String> jobSkills = parseCommaOrSemicolonSkills(job.getRequiredSkills());
            if (!jobSkills.isEmpty()) {
                for (String studentSkill : studentSkills) {
                    String normStudent = normalizeSkill(studentSkill);
                    if (normStudent.isEmpty()) {
                        continue;
                    }
                    boolean matched = jobSkills.stream()
                            .map(this::normalizeSkill)
                            .anyMatch(normJob -> skillsMatch(normStudent, normJob));
                    if (matched) {
                        matchedSkills.add(studentSkill);
                    }
                }
                if (!matchedSkills.isEmpty()) {
                    int denominator = Math.max(Math.min(jobSkills.size(), studentSkills.size()), 1);
                    int skillPoints = (int) Math.round(
                            Math.min(1.0, (double) matchedSkills.size() / denominator) * MAX_SKILL_POINTS
                    );
                    score += Math.max(skillPoints, 10);
                    reasons.add(
                            "Matches " + matchedSkills.size() + " skill"
                                    + (matchedSkills.size() == 1 ? "" : "s")
                                    + ": " + String.join(", ", matchedSkills)
                    );
                }
            } else {
                String haystack = (safeLower(job.getJobTitle()) + " " + safeLower(job.getJobDescription()));
                for (String studentSkill : studentSkills) {
                    String normStudent = normalizeSkill(studentSkill);
                    if (normStudent.length() >= 2 && containsToken(haystack, normStudent)) {
                        matchedSkills.add(studentSkill);
                    }
                }
                if (!matchedSkills.isEmpty()) {
                    int skillPoints = (int) Math.round(
                            Math.min(1.0, (double) matchedSkills.size() / 3.0) * MAX_SKILL_FALLBACK_POINTS
                    );
                    score += Math.max(skillPoints, 10);
                    reasons.add(
                            "Mentions " + matchedSkills.size() + " of your skill"
                                    + (matchedSkills.size() == 1 ? "" : "s")
                                    + ": " + String.join(", ", matchedSkills)
                    );
                }
            }
        }

        // 2. Target role match (up to 25 pts)
        boolean roleMatch = false;
        if (targetRole != null) {
            String lowerTarget = targetRole.toLowerCase(Locale.ROOT);
            String lowerTitle = safeLower(job.getJobTitle());
            if (!lowerTitle.isEmpty() && (lowerTitle.contains(lowerTarget) || lowerTarget.contains(lowerTitle))) {
                roleMatch = true;
                score += MAX_ROLE_POINTS;
                reasons.add("Matches target role: " + targetRole);
            } else {
                Set<String> targetTokens = meaningfulTokens(targetRole);
                Set<String> titleTokens = meaningfulTokens(job.getJobTitle());
                long overlap = targetTokens.stream().filter(titleTokens::contains).count();
                if (overlap > 0 && !targetTokens.isEmpty()) {
                    roleMatch = true;
                    int rolePoints = (int) Math.round(
                            ((double) overlap / targetTokens.size()) * MAX_ROLE_POINTS
                    );
                    score += Math.max(rolePoints, 8);
                    reasons.add("Aligns with target role: " + targetRole);
                }
            }
        }

        // 3. Preferred location match (up to 15 pts)
        boolean locationMatch = false;
        if (preferredLocation != null) {
            String lowerPref = preferredLocation.toLowerCase(Locale.ROOT);
            String lowerJobLocation = safeLower(job.getLocation());
            boolean prefWantsRemote = lowerPref.contains("remote");
            boolean jobIsRemote = job.getWorkMode() == WorkMode.REMOTE || lowerJobLocation.contains("remote");

            if (prefWantsRemote && jobIsRemote) {
                locationMatch = true;
                score += MAX_LOCATION_POINTS;
                reasons.add("Matches remote preference");
            } else if (!lowerJobLocation.isEmpty() && locationsMatch(lowerPref, lowerJobLocation)) {
                locationMatch = true;
                score += MAX_LOCATION_POINTS;
                reasons.add("Matches preferred location: " + job.getLocation());
            }
        }

        return new RecommendedJobResponse(
                JobResponse.fromEntity(job),
                Math.min(score, 100),
                matchedSkills,
                roleMatch,
                locationMatch,
                reasons
        );
    }

    private List<String> parseCommaOrSemicolonSkills(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split("[,;]"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private String normalizeSkill(String skill) {
        if (skill == null) {
            return "";
        }
        String normalized = skill.trim().toLowerCase(Locale.ROOT);
        if (normalized.endsWith(".js") && normalized.length() > 3) {
            normalized = normalized.substring(0, normalized.length() - 3);
        }
        return normalized.replaceAll("\\s+", " ");
    }

    private boolean skillsMatch(String normStudent, String normJob) {
        if (normStudent.isEmpty() || normJob.isEmpty()) {
            return false;
        }
        if (normStudent.equals(normJob)) {
            return true;
        }
        if (normStudent.length() >= 3 && normJob.length() >= 3) {
            return containsToken(normJob, normStudent) || containsToken(normStudent, normJob);
        }
        return false;
    }

    private boolean containsToken(String text, String token) {
        return meaningfulTokens(text).contains(token)
                || Pattern.compile("(?<![a-z0-9+#])" + Pattern.quote(token) + "(?![a-z0-9+#])")
                        .matcher(text)
                        .find();
    }

    private Set<String> meaningfulTokens(String value) {
        if (value == null || value.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(NON_ALNUM.split(value.toLowerCase(Locale.ROOT)))
                .map(String::trim)
                .filter(t -> t.length() >= 2 && !STOP_WORDS.contains(t))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private boolean locationsMatch(String prefLower, String jobLocLower) {
        if (jobLocLower.contains(prefLower) || prefLower.contains(jobLocLower)) {
            return true;
        }
        Set<String> prefTokens = meaningfulTokens(prefLower);
        Set<String> jobTokens = meaningfulTokens(jobLocLower);
        return prefTokens.stream()
                .filter(t -> t.length() >= 3)
                .anyMatch(jobTokens::contains);
    }

    private String safeLower(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeBlankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
