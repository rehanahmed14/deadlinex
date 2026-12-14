package com.deadlinex.dto;

import java.util.List;

public record PlannerResponse(
        List<ScheduledTaskDto> scheduledSessions,
        List<TaskResponse> unallocatedTasks,
        List<String> warnings,
        int totalScheduledMinutes,
        int totalAvailableMinutes
) {}
