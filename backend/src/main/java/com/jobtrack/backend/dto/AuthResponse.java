package com.jobtrack.backend.dto;

public record AuthResponse(
        String token,
        String tokenType,
        long expiresIn,
        StudentResponse student
) {
    public static AuthResponse of(String token, long expiresIn, StudentResponse student) {
        return new AuthResponse(token, "Bearer", expiresIn, student);
    }
}
