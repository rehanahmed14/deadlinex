package com.deadlinex.dto;

public record AuthResponse(
        String token,
        UserProfileDto user,
        boolean otpRequired,
        String message,
        String devOtp
) {
    public AuthResponse(String token, UserProfileDto user) {
        this(token, user, false, null, null);
    }
}
