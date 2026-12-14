package com.deadlinex.dto;

import com.deadlinex.model.enums.PriorityLevel;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record ScheduledTaskDto(
        Long id,
        Long taskId,
        String taskTitle,
        String subject,
        PriorityLevel priorityLevel,
        LocalDateTime taskDeadline,
        LocalDate scheduledDate,
        LocalTime startTime,
        LocalTime endTime,
        Integer allocatedMinutes,
        Boolean completed,
        Boolean manuallyRescheduled
) {}
