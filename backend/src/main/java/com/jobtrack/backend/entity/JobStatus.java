package com.jobtrack.backend.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import java.util.Arrays;

public enum JobStatus {
    DRAFT,
    PUBLISHED,
    CLOSED;

    @JsonCreator
    public static JobStatus fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase().replace('-', '_').replace(' ', '_');
        return Arrays.stream(values())
                .filter(status -> status.name().equals(normalized))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Invalid job status '" + value + "'. Allowed values: " + Arrays.toString(values())
                ));
    }
}
