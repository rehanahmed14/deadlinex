package com.deadlinex.service;

import com.deadlinex.dto.NotificationDto;
import com.deadlinex.dto.PagedResponse;
import com.deadlinex.exception.ResourceNotFoundException;
import com.deadlinex.model.Notification;
import com.deadlinex.model.Task;
import com.deadlinex.model.User;
import com.deadlinex.model.enums.NotificationType;
import com.deadlinex.model.enums.TaskStatus;
import com.deadlinex.repository.NotificationRepository;
import com.deadlinex.repository.TaskRepository;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final TaskRepository taskRepository;
    private final WhatsAppService whatsAppService;

    public NotificationService(NotificationRepository notificationRepository,
                               TaskRepository taskRepository,
                               WhatsAppService whatsAppService) {
        this.notificationRepository = notificationRepository;
        this.taskRepository = taskRepository;
        this.whatsAppService = whatsAppService;
    }

    /**
     * Runs every 5 minutes to generate deadline reminders and overdue alerts.
     * Protected by ShedLock so only one instance runs it in a multi-node cluster.
     */
    @Scheduled(fixedRate = 300000)
    @SchedulerLock(name = "generateScheduledReminders", lockAtLeastFor = "PT1M", lockAtMostFor = "PT4M")
    @Transactional
    public void generateScheduledReminders() {
        LocalDateTime now = LocalDateTime.now();
        List<Task> activeTasks = taskRepository.findByStatusNotAndDeadlineBetween(
                TaskStatus.COMPLETED, now.minusDays(30), now.plusDays(4));
        for (Task task : activeTasks) {
            evaluateTaskForNotification(task, now);
        }
    }

    @Transactional
    public void generateNotificationsForUser(User user) {
        LocalDateTime now = LocalDateTime.now();
        List<Task> tasks = taskRepository.findByUserIdAndStatusNotOrderByPriorityScoreDescDeadlineAsc(
                user.getId(), TaskStatus.COMPLETED);
        for (Task task : tasks) {
            evaluateTaskForNotification(task, now);
        }
    }

    public void evaluateTaskForNotification(Task task, LocalDateTime now) {
        if (task.getStatus() == TaskStatus.COMPLETED || task.getDeadline() == null) {
            return;
        }
        Duration remaining = Duration.between(now, task.getDeadline());
        long minutes = remaining.toMinutes();

        if (minutes <= 0) {
            createIfNotExists(task, NotificationType.OVERDUE,
                    "Overdue: " + task.getTitle(),
                    String.format("Your %s task '%s' passed its deadline.", task.getSubject(), task.getTitle()));
        } else if (minutes <= 60) {
            createIfNotExists(task, NotificationType.REMINDER_1_HOUR,
                    "Due in under 1 hour: " + task.getTitle(),
                    String.format("'%s' (%s) is due in %d minutes.", task.getTitle(), task.getSubject(), minutes));
        } else if (minutes <= 24 * 60) {
            createIfNotExists(task, NotificationType.REMINDER_1_DAY,
                    "Due within 24 hours: " + task.getTitle(),
                    String.format("'%s' (%s) is due tomorrow.", task.getTitle(), task.getSubject()));
        } else if (minutes <= 72 * 60) {
            createIfNotExists(task, NotificationType.REMINDER_3_DAYS,
                    "Upcoming in 3 days: " + task.getTitle(),
                    String.format("'%s' (%s) is due in less than 3 days.", task.getTitle(), task.getSubject()));
        }
    }

    private void createIfNotExists(Task task, NotificationType type, String title, String message) {
        Long userId = task.getUser().getId();
        if (notificationRepository.existsByUserIdAndTaskIdAndType(userId, task.getId(), type)) {
            return;
        }
        Notification n = new Notification();
        n.setUser(task.getUser());
        n.setTask(task);
        n.setType(type);
        n.setTitle(title);
        n.setMessage(message);
        n.setRead(false);
        notificationRepository.save(n);
        whatsAppService.sendDeadlineAlert(task.getUser(), title, message);
    }

    @Transactional
    public List<NotificationDto> getUserNotifications(User user) {
        generateNotificationsForUser(user);
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public PagedResponse<NotificationDto> getUserNotificationsPaged(User user, int page, int size) {
        generateNotificationsForUser(user);
        Page<Notification> result = notificationRepository.findByUserIdOrderByCreatedAtDesc(
                user.getId(), PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size))));
        return PagedResponse.from(result.map(this::toDto));
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(User user) {
        return notificationRepository.countByUserIdAndReadFalse(user.getId());
    }

    @Transactional
    public NotificationDto markAsRead(User user, Long notificationId) {
        Notification notification = notificationRepository.findByIdAndUserId(notificationId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        notification.setRead(true);
        return toDto(notificationRepository.save(notification));
    }

    @Transactional
    public void markAllAsRead(User user) {
        List<Notification> unread = notificationRepository.findByUserIdAndReadFalseOrderByCreatedAtDesc(user.getId());
        for (Notification n : unread) {
            n.setRead(true);
        }
        notificationRepository.saveAll(unread);
    }

    private NotificationDto toDto(Notification n) {
        return new NotificationDto(
                n.getId(),
                n.getTask() != null ? n.getTask().getId() : null,
                n.getTask() != null ? n.getTask().getTitle() : null,
                n.getType(),
                n.getTitle(),
                n.getMessage(),
                Boolean.TRUE.equals(n.getRead()),
                n.getCreatedAt()
        );
    }
}
