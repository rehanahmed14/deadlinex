package com.deadlinex.service;

import com.deadlinex.dto.AnalyticsResponse;
import com.deadlinex.dto.DashboardResponse;
import com.deadlinex.dto.TaskResponse;
import com.deadlinex.model.StudySession;
import com.deadlinex.model.Task;
import com.deadlinex.model.User;
import com.deadlinex.model.enums.TaskStatus;
import com.deadlinex.repository.NotificationRepository;
import com.deadlinex.repository.StudySessionRepository;
import com.deadlinex.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class AnalyticsService {

    private final TaskRepository taskRepository;
    private final StudySessionRepository studySessionRepository;
    private final NotificationRepository notificationRepository;
    private final PriorityService priorityService;
    private final TaskService taskService;
    private final NotificationService notificationService;

    public AnalyticsService(TaskRepository taskRepository,
                            StudySessionRepository studySessionRepository,
                            NotificationRepository notificationRepository,
                            PriorityService priorityService,
                            TaskService taskService,
                            NotificationService notificationService) {
        this.taskRepository = taskRepository;
        this.studySessionRepository = studySessionRepository;
        this.notificationRepository = notificationRepository;
        this.priorityService = priorityService;
        this.taskService = taskService;
        this.notificationService = notificationService;
    }

    @Transactional
    public DashboardResponse getDashboard(User user) {
        notificationService.generateNotificationsForUser(user);

        List<Task> allTasks = taskRepository.findByUserIdOrderByDeadlineAsc(user.getId());
        LocalDateTime now = LocalDateTime.now();

        for (Task t : allTasks) {
            if (t.getStatus() != TaskStatus.COMPLETED) {
                priorityService.calculateAndApplyPriority(t, user.getDailyStudyHours(), now);
            }
        }
        taskRepository.saveAll(allTasks);

        long total = allTasks.size();
        long completed = allTasks.stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();
        long pending = total - completed;
        long overdue = allTasks.stream()
                .filter(t -> t.getStatus() != TaskStatus.COMPLETED && !t.getDeadline().isAfter(now))
                .count();
        double completionPct = total == 0 ? 0.0 : Math.round((completed * 100.0 / total) * 10.0) / 10.0;

        List<TaskResponse> todaysPriority = allTasks.stream()
                .filter(t -> t.getStatus() != TaskStatus.COMPLETED)
                .sorted(Comparator.comparing(Task::getPriorityScore, Comparator.reverseOrder())
                        .thenComparing(Task::getDeadline))
                .limit(5)
                .map(taskService::toResponse)
                .toList();

        List<TaskResponse> upcoming = allTasks.stream()
                .filter(t -> t.getStatus() != TaskStatus.COMPLETED && t.getDeadline().isAfter(now))
                .sorted(Comparator.comparing(Task::getDeadline))
                .limit(5)
                .map(taskService::toResponse)
                .toList();

        List<StudySession> sessions = studySessionRepository.findByUserIdOrderByStartedAtDesc(user.getId());
        List<Map<String, Object>> weeklyProductivity = buildWeeklyProductivity(allTasks, sessions);
        long unreadNotifications = notificationRepository.countByUserIdAndReadFalse(user.getId());

        return new DashboardResponse(
                user.getFullName(),
                user.getCollegeName(),
                LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy")),
                total,
                completed,
                pending,
                overdue,
                completionPct,
                todaysPriority,
                upcoming,
                weeklyProductivity,
                unreadNotifications
        );
    }

    @Transactional(readOnly = true)
    public AnalyticsResponse getAnalytics(User user) {
        List<Task> allTasks = taskRepository.findByUserIdOrderByDeadlineAsc(user.getId());
        List<StudySession> sessions = studySessionRepository.findByUserIdOrderByStartedAtDesc(user.getId());
        LocalDateTime now = LocalDateTime.now();

        long total = allTasks.size();
        long completed = allTasks.stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();
        long pending = total - completed;
        long overdue = allTasks.stream()
                .filter(t -> t.getStatus() != TaskStatus.COMPLETED && !t.getDeadline().isAfter(now))
                .count();
        double completionPct = total == 0 ? 0.0 : Math.round((completed * 100.0 / total) * 10.0) / 10.0;

        long totalSeconds = sessions.stream().mapToLong(StudySession::getDurationSeconds).sum();
        double totalStudyHours = Math.round((totalSeconds / 3600.0) * 100.0) / 100.0;

        List<Map<String, Object>> weeklyProductivity = buildWeeklyProductivity(allTasks, sessions);

        // Subject-wise task distribution
        Map<String, Long> subjectCounts = new LinkedHashMap<>();
        for (Task t : allTasks) {
            subjectCounts.merge(t.getSubject(), 1L, Long::sum);
        }
        List<Map<String, Object>> subjectDistribution = new ArrayList<>();
        subjectCounts.forEach((subject, count) -> {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("subject", subject);
            entry.put("count", count);
            subjectDistribution.add(entry);
        });

        // Estimated vs Actual study minutes per task
        Map<Long, Long> actualSecondsByTask = new HashMap<>();
        for (StudySession s : sessions) {
            if (s.getTask() != null) {
                actualSecondsByTask.merge(s.getTask().getId(), s.getDurationSeconds(), Long::sum);
            }
        }
        List<Map<String, Object>> estimatedVsActual = new ArrayList<>();
        allTasks.stream().limit(10).forEach(t -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("taskTitle", t.getTitle());
            row.put("subject", t.getSubject());
            row.put("estimatedMinutes", t.getEstimatedMinutes());
            long actualMins = Math.round(actualSecondsByTask.getOrDefault(t.getId(), 0L) / 60.0);
            row.put("actualMinutes", actualMins);
            estimatedVsActual.add(row);
        });

        return new AnalyticsResponse(
                total,
                completed,
                pending,
                overdue,
                completionPct,
                totalStudyHours,
                weeklyProductivity,
                subjectDistribution,
                estimatedVsActual
        );
    }

    private List<Map<String, Object>> buildWeeklyProductivity(List<Task> tasks, List<StudySession> sessions) {
        List<Map<String, Object>> days = new ArrayList<>();
        LocalDate today = LocalDate.now();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("EEE");

        for (int i = 6; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            long completedCount = tasks.stream()
                    .filter(t -> t.getCompletedAt() != null && t.getCompletedAt().toLocalDate().equals(day))
                    .count();

            long studyMinutes = Math.round(sessions.stream()
                    .filter(s -> s.getStartedAt() != null && s.getStartedAt().toLocalDate().equals(day))
                    .mapToLong(StudySession::getDurationSeconds)
                    .sum() / 60.0);

            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("date", day.toString());
            entry.put("label", day.format(fmt));
            entry.put("completedTasks", completedCount);
            entry.put("studyMinutes", studyMinutes);
            days.add(entry);
        }
        return days;
    }
}
