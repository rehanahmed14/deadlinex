package com.deadlinex.service;

import com.deadlinex.dto.PagedResponse;
import com.deadlinex.dto.TaskRequest;
import com.deadlinex.dto.TaskResponse;
import com.deadlinex.exception.ResourceNotFoundException;
import com.deadlinex.model.Task;
import com.deadlinex.model.User;
import com.deadlinex.model.enums.TaskCategory;
import com.deadlinex.model.enums.TaskStatus;
import com.deadlinex.repository.NotificationRepository;
import com.deadlinex.repository.ScheduledTaskRepository;
import com.deadlinex.repository.StudySessionRepository;
import com.deadlinex.repository.TaskRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final PriorityService priorityService;
    private final ScheduledTaskRepository scheduledTaskRepository;
    private final NotificationRepository notificationRepository;
    private final StudySessionRepository studySessionRepository;

    public TaskService(TaskRepository taskRepository,
                       PriorityService priorityService,
                       ScheduledTaskRepository scheduledTaskRepository,
                       NotificationRepository notificationRepository,
                       StudySessionRepository studySessionRepository) {
        this.taskRepository = taskRepository;
        this.priorityService = priorityService;
        this.scheduledTaskRepository = scheduledTaskRepository;
        this.notificationRepository = notificationRepository;
        this.studySessionRepository = studySessionRepository;
    }

    @Transactional
    public TaskResponse createTask(User user, TaskRequest request) {
        Task task = new Task();
        task.setUser(user);
        applyRequestFields(task, request);
        if (task.getStatus() == TaskStatus.COMPLETED) {
            task.setCompletedAt(LocalDateTime.now());
        }
        priorityService.calculateAndApplyPriority(task, user.getDailyStudyHours());
        Task saved = taskRepository.save(task);
        return toResponse(saved);
    }

    @Transactional
    public TaskResponse updateTask(User user, Long taskId, TaskRequest request) {
        Task task = getOwnedTask(user.getId(), taskId);
        TaskStatus previousStatus = task.getStatus();
        applyRequestFields(task, request);

        if (task.getStatus() == TaskStatus.COMPLETED && previousStatus != TaskStatus.COMPLETED) {
            task.setCompletedAt(LocalDateTime.now());
        } else if (task.getStatus() != TaskStatus.COMPLETED) {
            task.setCompletedAt(null);
        }

        priorityService.calculateAndApplyPriority(task, user.getDailyStudyHours());
        Task saved = taskRepository.save(task);
        return toResponse(saved);
    }

    @Transactional
    public TaskResponse markComplete(User user, Long taskId) {
        Task task = getOwnedTask(user.getId(), taskId);
        task.setStatus(TaskStatus.COMPLETED);
        task.setCompletedAt(LocalDateTime.now());
        priorityService.calculateAndApplyPriority(task, user.getDailyStudyHours());
        Task saved = taskRepository.save(task);
        return toResponse(saved);
    }

    @Transactional
    public TaskResponse updateStatus(User user, Long taskId, TaskStatus status) {
        Task task = getOwnedTask(user.getId(), taskId);
        task.setStatus(status);
        task.setCompletedAt(status == TaskStatus.COMPLETED ? LocalDateTime.now() : null);
        priorityService.calculateAndApplyPriority(task, user.getDailyStudyHours());
        Task saved = taskRepository.save(task);
        return toResponse(saved);
    }

    @Transactional
    public void deleteTask(User user, Long taskId) {
        Task task = getOwnedTask(user.getId(), taskId);
        scheduledTaskRepository.deleteByTaskId(task.getId());
        notificationRepository.deleteByTaskId(task.getId());
        studySessionRepository.deleteByTaskId(task.getId());
        taskRepository.delete(task);
    }

    @Transactional(readOnly = true)
    public TaskResponse getTask(User user, Long taskId) {
        Task task = getOwnedTask(user.getId(), taskId);
        return toResponse(task);
    }

    @Transactional
    public List<TaskResponse> listTasks(User user,
                                        String query,
                                        String subject,
                                        TaskCategory category,
                                        TaskStatus status,
                                        String sortBy) {
        String cleanQuery = (query != null && !query.isBlank()) ? query.trim() : null;
        String cleanSubject = (subject != null && !subject.isBlank()) ? subject.trim() : null;

        List<Task> tasks = taskRepository.searchAndFilterByDeadline(
                user.getId(), cleanQuery, cleanSubject, category, status);

        for (Task t : tasks) {
            if (t.getStatus() != TaskStatus.COMPLETED) {
                priorityService.calculateAndApplyPriority(t, user.getDailyStudyHours());
            }
        }
        taskRepository.saveAll(tasks);

        if ("priority".equalsIgnoreCase(sortBy)) {
            tasks.sort(Comparator.comparing(Task::getPriorityScore, Comparator.reverseOrder())
                    .thenComparing(Task::getDeadline));
        }

        return tasks.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public PagedResponse<TaskResponse> listTasksPaged(User user,
                                                      String query,
                                                      String subject,
                                                      TaskCategory category,
                                                      TaskStatus status,
                                                      String sortBy,
                                                      int page,
                                                      int size) {
        String cleanQuery = (query != null && !query.isBlank()) ? query.trim() : null;
        String cleanSubject = (subject != null && !subject.isBlank()) ? subject.trim() : null;
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));

        Sort sort = "priority".equalsIgnoreCase(sortBy)
                ? Sort.by(Sort.Order.desc("priorityScore"), Sort.Order.asc("deadline"))
                : Sort.by(Sort.Order.asc("deadline"));

        Pageable pageable = PageRequest.of(safePage, safeSize, sort);
        Page<Task> result = taskRepository.searchAndFilterPaged(
                user.getId(), cleanQuery, cleanSubject, category, status, pageable);
        return PagedResponse.from(result.map(this::toResponse));
    }

    @Transactional
    public List<TaskResponse> getPrioritizedPendingTasks(User user) {
        List<Task> pending = taskRepository.findByUserIdAndStatusNotOrderByPriorityScoreDescDeadlineAsc(
                user.getId(), TaskStatus.COMPLETED);
        for (Task t : pending) {
            priorityService.calculateAndApplyPriority(t, user.getDailyStudyHours());
        }
        taskRepository.saveAll(pending);
        pending.sort(Comparator.comparing(Task::getPriorityScore, Comparator.reverseOrder())
                .thenComparing(Task::getDeadline));
        return pending.stream().map(this::toResponse).toList();
    }

    public Task getOwnedTask(Long userId, Long taskId) {
        return taskRepository.findByIdAndUserId(taskId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
    }

    private void applyRequestFields(Task task, TaskRequest request) {
        task.setTitle(request.title().trim());
        task.setDescription(request.description() != null ? request.description().trim() : null);
        task.setSubject(request.subject().trim());
        task.setCategory(request.category());
        task.setDeadline(request.deadline());
        task.setEstimatedMinutes(request.estimatedMinutes());
        task.setDifficulty(request.difficulty());
        task.setStatus(request.status() != null ? request.status() : TaskStatus.PENDING);
    }

    public TaskResponse toResponse(Task task) {
        boolean overdue = task.getStatus() != TaskStatus.COMPLETED
                && task.getDeadline() != null
                && !task.getDeadline().isAfter(LocalDateTime.now());
        return new TaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getSubject(),
                task.getCategory(),
                task.getDeadline(),
                task.getEstimatedMinutes(),
                task.getDifficulty(),
                task.getStatus(),
                task.getPriorityScore(),
                task.getPriorityLevel(),
                task.getUrgencyScore(),
                task.getDifficultyScore(),
                task.getTimeRequirementScore(),
                overdue,
                task.getCompletedAt(),
                task.getCreatedAt(),
                task.getUpdatedAt()
        );
    }
}
