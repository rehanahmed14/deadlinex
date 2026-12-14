package com.deadlinex.dto;

import java.util.List;
import java.util.Map;

public record AnalyticsResponse(
        long totalTasks,
        long completedTasks,
        long pendingTasks,
        long overdueTasks,
        double completionPercentage,
        double totalStudyHours,
        List<Map<String, Object>> weeklyProductivity,
        List<Map<String, Object>> subjectDistribution,
        List<Map<String, Object>> estimatedVsActualByTask
) {}
