package com.jobtrack.backend.dto;

import java.util.List;

public record RecommendedJobResponse(
        JobResponse job,
        int matchScore,
        List<String> matchedSkills,
        boolean roleMatch,
        boolean locationMatch,
        List<String> matchReasons
) {
}
