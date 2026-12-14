package com.deadlinex.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.DayOfWeek;
import java.time.LocalTime;

public record AvailabilityDto(
        @NotNull DayOfWeek dayOfWeek,
        @NotNull @Min(0) @Max(960) Integer availableMinutes,
        @NotNull LocalTime preferredStartTime,
        @NotNull LocalTime preferredEndTime,
        @NotNull Boolean active
) {}
