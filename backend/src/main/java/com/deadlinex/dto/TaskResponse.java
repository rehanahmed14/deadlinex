package com.deadlinex.dto;

import com.deadlinex.model.enums.PriorityLevel;
import com.deadlinex.model.enums.TaskCategory;
import com.deadlinex.model.enums.TaskDifficulty;
import com.deadlinex.model.enums.TaskStatus;
import java.time.LocalDateTime;

public record TaskResponse(
        Long id,
        String title,
        String description,
        String subject,
        TaskCategory category,
        LocalDateTime deadline,
        Integer estimatedMinutes,
        TaskDifficulty difficulty,
        TaskStatus status,
        Double priorityScore,
        PriorityLevel priorityLevel,
        Double urgencyScore,
        Double difficultyScore,
        Double timeRequirementScore,
        boolean overdue,
        LocalDateTime completedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
