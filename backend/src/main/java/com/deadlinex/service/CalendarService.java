package com.deadlinex.service;

import com.deadlinex.dto.CalendarEventDto;
import com.deadlinex.model.ScheduledTask;
import com.deadlinex.model.Task;
import com.deadlinex.model.User;
import com.deadlinex.model.enums.PriorityLevel;
import com.deadlinex.model.enums.TaskStatus;
import com.deadlinex.repository.ScheduledTaskRepository;
import com.deadlinex.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class CalendarService {

    private final TaskRepository taskRepository;
    private final ScheduledTaskRepository scheduledTaskRepository;
    private final PriorityService priorityService;

    public CalendarService(TaskRepository taskRepository,
                           ScheduledTaskRepository scheduledTaskRepository,
                           PriorityService priorityService) {
        this.taskRepository = taskRepository;
        this.scheduledTaskRepository = scheduledTaskRepository;
        this.priorityService = priorityService;
    }

    @Transactional
    public List<CalendarEventDto> getCalendarEvents(User user) {
        List<CalendarEventDto> events = new ArrayList<>();

        List<Task> tasks = taskRepository.findByUserIdOrderByDeadlineAsc(user.getId());
        for (Task t : tasks) {
            if (t.getStatus() != TaskStatus.COMPLETED) {
                priorityService.calculateAndApplyPriority(t, user.getDailyStudyHours());
            }
            String color = resolveTaskColor(t);
            LocalDateTime start = t.getDeadline();
            LocalDateTime end = start.plusMinutes(30);

            events.add(new CalendarEventDto(
                    "task-" + t.getId(),
                    "[" + t.getCategory().name().replace('_', ' ') + "] " + t.getTitle(),
                    start,
                    end,
                    color,
                    "DEADLINE",
                    t.getId(),
                    t.getSubject(),
                    t.getCategory().name(),
                    t.getStatus().name(),
                    t.getPriorityLevel(),
                    t.getPriorityScore(),
                    t.getEstimatedMinutes()
            ));
        }
        taskRepository.saveAll(tasks);

        LocalDate rangeStart = LocalDate.now().minusMonths(1);
        LocalDate rangeEnd = LocalDate.now().plusMonths(3);
        List<ScheduledTask> scheduled = scheduledTaskRepository
                .findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscStartTimeAsc(
                        user.getId(), rangeStart, rangeEnd);

        for (ScheduledTask st : scheduled) {
            Task t = st.getTask();
            LocalDateTime start = LocalDateTime.of(st.getScheduledDate(), st.getStartTime());
            LocalDateTime end = LocalDateTime.of(st.getScheduledDate(), st.getEndTime());
            String color = Boolean.TRUE.equals(st.getCompleted()) ? "#22C55E" : "#7C6CF0";

            events.add(new CalendarEventDto(
                    "study-" + st.getId(),
                    "Study: " + t.getTitle(),
                    start,
                    end,
                    color,
                    "STUDY_SESSION",
                    t.getId(),
                    t.getSubject(),
                    t.getCategory().name(),
                    Boolean.TRUE.equals(st.getCompleted()) ? "COMPLETED" : "SCHEDULED",
                    t.getPriorityLevel(),
                    t.getPriorityScore(),
                    st.getAllocatedMinutes()
            ));
        }

        return events;
    }

    private String resolveTaskColor(Task task) {
        if (task.getStatus() == TaskStatus.COMPLETED) {
            return "#22C55E"; // Green = Completed
        }
        PriorityLevel level = task.getPriorityLevel();
        if (level == PriorityLevel.CRITICAL) {
            return "#EF4444"; // Red = Critical
        }
        if (level == PriorityLevel.HIGH) {
            return "#F59E0B"; // Orange = High
        }
        return "#3B82F6"; // Blue = Medium / Low
    }
}
