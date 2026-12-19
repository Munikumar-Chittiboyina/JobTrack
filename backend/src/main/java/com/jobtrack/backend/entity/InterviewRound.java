package com.jobtrack.backend.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import java.util.Arrays;

public enum InterviewRound {
    TECHNICAL,
    HR,
    MANAGERIAL,
    FINAL;

    @JsonCreator
    public static InterviewRound fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase().replace('-', '_').replace(' ', '_');
        return Arrays.stream(values())
                .filter(round -> round.name().equals(normalized))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Invalid interviewRound '" + value + "'. Allowed values: " + Arrays.toString(values())
                ));
    }
}
