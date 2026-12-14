package com.deadlinex.dto;

import com.deadlinex.model.enums.PriorityLevel;
import java.time.LocalDateTime;

public record CalendarEventDto(
        String id,
        String title,
        LocalDateTime start,
        LocalDateTime end,
        String color,
        String eventType,
        Long taskId,
        String subject,
        String category,
        String status,
        PriorityLevel priorityLevel,
        Double priorityScore,
        Integer estimatedMinutes
) {}
