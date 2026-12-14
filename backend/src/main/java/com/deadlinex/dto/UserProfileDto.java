package com.deadlinex.dto;

public record UserProfileDto(
        Long id,
        String fullName,
        String email,
        String collegeName,
        Double dailyStudyHours,
        String themePreference,
        String whatsappNumber,
        Boolean whatsappEnabled
) {}
