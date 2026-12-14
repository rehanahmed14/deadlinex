package com.deadlinex;

import com.deadlinex.dto.PlannerGenerateRequest;
import com.deadlinex.dto.PlannerResponse;
import com.deadlinex.dto.RescheduleRequest;
import com.deadlinex.exception.BadRequestException;
import com.deadlinex.model.ScheduledTask;
import com.deadlinex.model.Task;
import com.deadlinex.model.User;
import com.deadlinex.model.enums.TaskCategory;
import com.deadlinex.model.enums.TaskDifficulty;
import com.deadlinex.model.enums.TaskStatus;
import com.deadlinex.repository.ScheduledTaskRepository;
import com.deadlinex.repository.StudyAvailabilityRepository;
import com.deadlinex.repository.TaskRepository;
import com.deadlinex.service.PlannerService;
import com.deadlinex.service.PriorityService;
import com.deadlinex.service.TaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlannerServiceTest {

    @Mock private ScheduledTaskRepository scheduledTaskRepository;
    @Mock private StudyAvailabilityRepository availabilityRepository;
    @Mock private TaskRepository taskRepository;
    @Mock private TaskService taskService;

    private PlannerService plannerService;
    private User user;

    @BeforeEach
    void setUp() {
        plannerService = new PlannerService(
                scheduledTaskRepository, availabilityRepository, taskRepository,
                new PriorityService(), taskService);
        user = new User();
        user.setId(1L);
        user.setFullName("Test Student");
        user.setEmail("student@college.edu");
        user.setDailyStudyHours(3.0);
    }

    @Test
    void generatePlanRespectsDailyCapacityAndReportsUnallocatedTasks() {
        Task t1 = makeTask(10L, "Java Assignment", 120, LocalDateTime.now().plusDays(1), TaskDifficulty.HARD);
        Task t2 = makeTask(11L, "DSA Prep", 180, LocalDateTime.now().plusDays(1), TaskDifficulty.MEDIUM);

        when(availabilityRepository.findByUserIdOrderByDayOfWeekAsc(1L)).thenReturn(List.of());
        when(taskRepository.findByUserIdAndStatusNotOrderByPriorityScoreDescDeadlineAsc(1L, TaskStatus.COMPLETED))
                .thenReturn(new java.util.ArrayList<>(List.of(t1, t2)));
        when(scheduledTaskRepository.findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscStartTimeAsc(
                any(), any(), any())).thenReturn(List.of());

        PlannerResponse response = plannerService.generatePlan(
                user, new PlannerGenerateRequest(LocalDate.now(), 1, 3.0));

        assertEquals(180, response.totalAvailableMinutes());
        assertFalse(response.warnings().isEmpty());
        assertEquals(1, response.unallocatedTasks().size());
    }

    @Test
    void rescheduleRejectsOverlappingSession() {
        Task t1 = makeTask(10L, "Java Assignment", 60, LocalDateTime.now().plusDays(2), TaskDifficulty.MEDIUM);
        Task t2 = makeTask(11L, "Python Lab", 60, LocalDateTime.now().plusDays(2), TaskDifficulty.EASY);

        LocalDate today = LocalDate.now();
        ScheduledTask existing1 = new ScheduledTask();
        existing1.setId(100L);
        existing1.setUser(user);
        existing1.setTask(t1);
        existing1.setScheduledDate(today);
        existing1.setStartTime(LocalTime.of(17, 0));
        existing1.setEndTime(LocalTime.of(18, 0));

        ScheduledTask existing2 = new ScheduledTask();
        existing2.setId(101L);
        existing2.setUser(user);
        existing2.setTask(t2);
        existing2.setScheduledDate(today);
        existing2.setStartTime(LocalTime.of(18, 30));
        existing2.setEndTime(LocalTime.of(19, 30));

        when(scheduledTaskRepository.findByIdAndUserId(101L, 1L)).thenReturn(Optional.of(existing2));
        when(scheduledTaskRepository.findByUserIdAndScheduledDateOrderByStartTimeAsc(1L, today))
                .thenReturn(List.of(existing1, existing2));

        assertThrows(BadRequestException.class, () ->
                plannerService.rescheduleSession(user, 101L,
                        new RescheduleRequest(today, LocalTime.of(17, 30), LocalTime.of(18, 30))));
    }

    private Task makeTask(Long id, String title, int minutes, LocalDateTime deadline, TaskDifficulty diff) {
        Task t = new Task();
        t.setId(id);
        t.setUser(user);
        t.setTitle(title);
        t.setSubject("CS");
        t.setCategory(TaskCategory.ASSIGNMENT);
        t.setEstimatedMinutes(minutes);
        t.setDeadline(deadline);
        t.setDifficulty(diff);
        t.setStatus(TaskStatus.PENDING);
        return t;
    }
}
