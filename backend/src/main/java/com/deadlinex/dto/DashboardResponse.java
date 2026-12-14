package com.deadlinex.dto;

import java.util.List;
import java.util.Map;

public record DashboardResponse(
        String userName,
        String collegeName,
        String currentDate,
        long totalTasks,
        long completedTasks,
        long pendingTasks,
        long overdueTasks,
        double completionPercentage,
        List<TaskResponse> todaysPriorityTasks,
        List<TaskResponse> upcomingDeadlines,
        List<Map<String, Object>> weeklyProductivity,
        long unreadNotifications
) {}
