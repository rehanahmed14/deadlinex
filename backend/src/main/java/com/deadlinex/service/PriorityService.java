package com.deadlinex.service;

import com.deadlinex.model.Task;
import com.deadlinex.model.enums.PriorityLevel;
import com.deadlinex.model.enums.TaskDifficulty;
import com.deadlinex.model.enums.TaskStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Intelligent Task Priority Engine.
 * Calculates priority using:
 *   Priority Score = (Urgency * 0.50) + (Difficulty * 0.20) + (Time Requirement * 0.30)
 */
@Service
public class PriorityService {

    public void calculateAndApplyPriority(Task task, double dailyStudyHours) {
        calculateAndApplyPriority(task, dailyStudyHours, LocalDateTime.now());
    }

    public void calculateAndApplyPriority(Task task, double dailyStudyHours, LocalDateTime referenceNow) {
        if (task == null) {
            return;
        }
        LocalDateTime now = referenceNow != null ? referenceNow : LocalDateTime.now();

        if (task.getStatus() == TaskStatus.COMPLETED) {
            task.setUrgencyScore(0.0);
            task.setDifficultyScore(0.0);
            task.setTimeRequirementScore(0.0);
            task.setPriorityScore(0.0);
            task.setPriorityLevel(PriorityLevel.LOW);
            return;
        }

        double urgency = calculateUrgencyScore(task.getDeadline(), now);
        double difficulty = calculateDifficultyScore(task.getDifficulty());
        double timeRequirement = calculateTimeRequirementScore(
                task.getEstimatedMinutes(),
                dailyStudyHours,
                task.getDeadline(),
                now
        );

        double rawScore = (urgency * 0.50) + (difficulty * 0.20) + (timeRequirement * 0.30);
        double roundedScore = roundOneDecimal(Math.min(100.0, Math.max(0.0, rawScore)));

        boolean isOverdue = task.getDeadline() != null && !task.getDeadline().isAfter(now);
        PriorityLevel level;
        if (isOverdue) {
            level = PriorityLevel.CRITICAL;
            roundedScore = Math.max(roundedScore, 75.0);
        } else {
            level = classifyPriority(roundedScore);
        }

        task.setUrgencyScore(urgency);
        task.setDifficultyScore(difficulty);
        task.setTimeRequirementScore(timeRequirement);
        task.setPriorityScore(roundedScore);
        task.setPriorityLevel(level);
    }

    public double calculateUrgencyScore(LocalDateTime deadline, LocalDateTime now) {
        if (deadline == null) {
            return 10.0;
        }
        Duration remaining = Duration.between(now, deadline);
        long minutesRemaining = remaining.toMinutes();

        if (minutesRemaining <= 0) {
            return 100.0; // Overdue
        }
        double hoursRemaining = minutesRemaining / 60.0;
        if (hoursRemaining < 24.0) {
            return 90.0; // Less than 24 hours
        }
        if (hoursRemaining < 48.0) {
            return 75.0; // 1 day remaining
        }
        if (hoursRemaining <= 96.0) {
            return 50.0; // 2-3 days remaining
        }
        if (hoursRemaining <= 168.0) {
            return 30.0; // 4-7 days remaining
        }
        return 10.0; // More than 7 days remaining
    }

    public double calculateDifficultyScore(TaskDifficulty difficulty) {
        if (difficulty == null) {
            return TaskDifficulty.MEDIUM.getScore();
        }
        return difficulty.getScore();
    }

    public double calculateTimeRequirementScore(Integer estimatedMinutes,
                                                double dailyStudyHours,
                                                LocalDateTime deadline,
                                                LocalDateTime now) {
        int estMins = (estimatedMinutes == null || estimatedMinutes <= 0) ? 30 : estimatedMinutes;
        double effectiveDailyHours = (dailyStudyHours <= 0) ? 2.0 : dailyStudyHours;
        double dailyAvailableMinutes = effectiveDailyHours * 60.0;

        if (deadline == null) {
            return roundOneDecimal(Math.min(100.0, (estMins / dailyAvailableMinutes) * 50.0));
        }

        Duration remaining = Duration.between(now, deadline);
        long minutesRemaining = remaining.toMinutes();
        if (minutesRemaining <= 0) {
            return 100.0;
        }

        double remainingDays = Math.max(minutesRemaining / (60.0 * 24.0), 0.25);
        double totalAvailableStudyMinutes = dailyAvailableMinutes * remainingDays;
        double pressureRatio = estMins / Math.max(totalAvailableStudyMinutes, 1.0);

        double score = Math.min(100.0, Math.max(5.0, pressureRatio * 100.0));
        return roundOneDecimal(score);
    }

    public PriorityLevel classifyPriority(double score) {
        if (score >= 75.0) {
            return PriorityLevel.CRITICAL;
        } else if (score >= 50.0) {
            return PriorityLevel.HIGH;
        } else if (score >= 25.0) {
            return PriorityLevel.MEDIUM;
        }
        return PriorityLevel.LOW;
    }

    private double roundOneDecimal(double val) {
        return Math.round(val * 10.0) / 10.0;
    }
}
