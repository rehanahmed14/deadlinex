package com.deadlinex.dto;

import jakarta.validation.constraints.*;

public record UpdateProfileRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120)
        String fullName,

        @Size(max = 180)
        String collegeName,

        @NotNull(message = "Daily study hours is required")
        @DecimalMin(value = "0.5", message = "Daily study hours must be at least 0.5")
        @DecimalMax(value = "16.0", message = "Daily study hours cannot exceed 16")
        Double dailyStudyHours,

        @Pattern(regexp = "^(dark|light)$", message = "Theme must be dark or light")
        String themePreference,

        @Pattern(regexp = "^(\\+[1-9]\\d{6,14})?$", message = "WhatsApp number must be in international E.164 format (e.g. +919876543210)")
        String whatsappNumber,

        Boolean whatsappEnabled
) {}
