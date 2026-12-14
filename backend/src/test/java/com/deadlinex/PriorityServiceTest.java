package com.deadlinex;

import com.deadlinex.model.Task;
import com.deadlinex.model.enums.PriorityLevel;
import com.deadlinex.model.enums.TaskCategory;
import com.deadlinex.model.enums.TaskDifficulty;
import com.deadlinex.model.enums.TaskStatus;
import com.deadlinex.service.PriorityService;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class PriorityServiceTest {

    private final PriorityService priorityService = new PriorityService();
    private final LocalDateTime now = LocalDateTime.of(2026, 10, 15, 10, 0);

    @Test
    void urgencyScoreTiersMatchSpecification() {
        assertEquals(10.0, priorityService.calculateUrgencyScore(now.plusDays(10), now));
        assertEquals(30.0, priorityService.calculateUrgencyScore(now.plusDays(5), now));
        assertEquals(50.0, priorityService.calculateUrgencyScore(now.plusDays(3), now));
        assertEquals(75.0, priorityService.calculateUrgencyScore(now.plusHours(30), now));
        assertEquals(90.0, priorityService.calculateUrgencyScore(now.plusHours(12), now));
        assertEquals(100.0, priorityService.calculateUrgencyScore(now.minusHours(2), now));
    }

    @Test
    void overdueTaskIsAlwaysCritical() {
        Task task = buildTask(now.minusHours(3), 30, TaskDifficulty.EASY, TaskStatus.PENDING);
        priorityService.calculateAndApplyPriority(task, 6.0, now);

        assertEquals(PriorityLevel.CRITICAL, task.getPriorityLevel());
        assertTrue(task.getPriorityScore() >= 75.0);
    }

    @Test
    void completedTaskHasZeroPriority() {
        Task task = buildTask(now.plusHours(5), 180, TaskDifficulty.HARD, TaskStatus.COMPLETED);
        priorityService.calculateAndApplyPriority(task, 2.0, now);

        assertEquals(0.0, task.getPriorityScore());
        assertEquals(PriorityLevel.LOW, task.getPriorityLevel());
    }

    @Test
    void highTimePressureIncreasesPriorityScore() {
        Task highPressure = buildTask(now.plusHours(20), 240, TaskDifficulty.HARD, TaskStatus.PENDING);
        Task lowPressure = buildTask(now.plusHours(20), 30, TaskDifficulty.EASY, TaskStatus.PENDING);

        priorityService.calculateAndApplyPriority(highPressure, 2.0, now);
        priorityService.calculateAndApplyPriority(lowPressure, 6.0, now);

        assertTrue(highPressure.getTimeRequirementScore() > lowPressure.getTimeRequirementScore());
        assertTrue(highPressure.getPriorityScore() > lowPressure.getPriorityScore());
        assertEquals(PriorityLevel.CRITICAL, highPressure.getPriorityLevel());
    }

    @Test
    void farDeadlineEasyTaskIsLowPriority() {
        Task task = buildTask(now.plusDays(14), 30, TaskDifficulty.EASY, TaskStatus.PENDING);
        priorityService.calculateAndApplyPriority(task, 4.0, now);

        assertEquals(PriorityLevel.LOW, task.getPriorityLevel());
        assertTrue(task.getPriorityScore() < 25.0);
    }

    private Task buildTask(LocalDateTime deadline, int estimatedMinutes,
                           TaskDifficulty difficulty, TaskStatus status) {
        Task t = new Task();
        t.setTitle("Sample Task");
        t.setSubject("Algorithms");
        t.setCategory(TaskCategory.ASSIGNMENT);
        t.setDeadline(deadline);
        t.setEstimatedMinutes(estimatedMinutes);
        t.setDifficulty(difficulty);
        t.setStatus(status);
        return t;
    }
}
