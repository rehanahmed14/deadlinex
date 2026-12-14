package com.deadlinex.dto;

import com.deadlinex.model.enums.SessionStatus;
import java.time.LocalDateTime;

public record StudySessionDto(
        Long id,
        Long taskId,
        String taskTitle,
        String subject,
        LocalDateTime startedAt,
        LocalDateTime pausedAt,
        LocalDateTime endedAt,
        Long durationSeconds,
        Long accumulatedSeconds,
        SessionStatus status,
        String notes
) {}
