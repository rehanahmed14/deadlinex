package com.deadlinex.dto;

import com.deadlinex.model.enums.TaskCategory;
import com.deadlinex.model.enums.TaskDifficulty;
import com.deadlinex.model.enums.TaskStatus;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;

public record TaskRequest(
        @NotBlank(message = "Task title is required")
        @Size(max = 200, message = "Title cannot exceed 200 characters")
        String title,

        String description,

        @NotBlank(message = "Subject is required")
        @Size(max = 120, message = "Subject cannot exceed 120 characters")
        String subject,

        @NotNull(message = "Category is required")
        TaskCategory category,

        @NotNull(message = "Deadline is required")
        LocalDateTime deadline,

        @NotNull(message = "Estimated duration is required")
        @Min(value = 15, message = "Estimated duration must be at least 15 minutes")
        @Max(value = 6000, message = "Estimated duration cannot exceed 100 hours")
        Integer estimatedMinutes,

        @NotNull(message = "Difficulty is required")
        TaskDifficulty difficulty,

        TaskStatus status
) {}
