package com.deadlinex.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;

public record PlannerGenerateRequest(
        LocalDate startDate,
        @Min(1) @Max(14) Integer days,
        Double overrideDailyHours
) {}
