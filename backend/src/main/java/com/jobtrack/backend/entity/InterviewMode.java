package com.jobtrack.backend.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import java.util.Arrays;

public enum InterviewMode {
    ONLINE,
    OFFLINE;

    @JsonCreator
    public static InterviewMode fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase().replace('-', '_').replace(' ', '_');
        return Arrays.stream(values())
                .filter(mode -> mode.name().equals(normalized))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Invalid interviewMode '" + value + "'. Allowed values: " + Arrays.toString(values())
                ));
    }
}
