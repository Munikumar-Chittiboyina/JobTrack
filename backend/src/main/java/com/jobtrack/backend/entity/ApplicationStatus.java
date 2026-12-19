package com.jobtrack.backend.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import java.util.Arrays;

public enum ApplicationStatus {
    SAVED,
    APPLIED,
    SHORTLISTED,
    INTERVIEW,
    SELECTED,
    OFFER,
    REJECTED;

    @JsonCreator
    public static ApplicationStatus fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase().replace('-', '_').replace(' ', '_');
        return Arrays.stream(values())
                .filter(status -> status.name().equals(normalized))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Invalid status '" + value + "'. Allowed values: " + Arrays.toString(values())
                ));
    }
}
