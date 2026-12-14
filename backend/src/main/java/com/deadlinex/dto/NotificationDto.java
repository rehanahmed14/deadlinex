package com.deadlinex.dto;

import com.deadlinex.model.enums.NotificationType;
import java.time.LocalDateTime;

public record NotificationDto(
        Long id,
        Long taskId,
        String taskTitle,
        NotificationType type,
        String title,
        String message,
        boolean read,
        LocalDateTime createdAt
) {}
