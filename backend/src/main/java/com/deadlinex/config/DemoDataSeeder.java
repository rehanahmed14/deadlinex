package com.deadlinex.config;

import com.deadlinex.dto.PlannerGenerateRequest;
import com.deadlinex.model.*;
import com.deadlinex.model.enums.*;
import com.deadlinex.repository.*;
import com.deadlinex.service.NotificationService;
import com.deadlinex.service.PlannerService;
import com.deadlinex.service.PriorityService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Component
@ConditionalOnProperty(name = "app.seed-demo.enabled", havingValue = "true", matchIfMissing = true)
public class DemoDataSeeder implements CommandLineRunner {

    public static final String DEMO_EMAIL = "student@deadlinex.edu";

    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final StudyAvailabilityRepository availabilityRepository;
    private final StudySessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final PriorityService priorityService;
    private final PlannerService plannerService;
    private final NotificationService notificationService;

    public DemoDataSeeder(UserRepository userRepository,
                          TaskRepository taskRepository,
                          StudyAvailabilityRepository availabilityRepository,
                          StudySessionRepository sessionRepository,
                          PasswordEncoder passwordEncoder,
                          PriorityService priorityService,
                          PlannerService plannerService,
                          NotificationService notificationService) {
        this.userRepository = userRepository;
        this.taskRepository = taskRepository;
        this.availabilityRepository = availabilityRepository;
        this.sessionRepository = sessionRepository;
        this.passwordEncoder = passwordEncoder;
        this.priorityService = priorityService;
        this.plannerService = plannerService;
        this.notificationService = notificationService;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.existsByEmailIgnoreCase(DEMO_EMAIL)) {
            return;
        }

        User student = new User();
        student.setFullName("Aarav Sharma");
        student.setEmail(DEMO_EMAIL);
        student.setPasswordHash(passwordEncoder.encode("Student@2026"));
        student.setCollegeName("National Institute of Technology");
        student.setDailyStudyHours(4.0);
        student.setThemePreference("dark");
        student = userRepository.save(student);

        for (DayOfWeek day : DayOfWeek.values()) {
            StudyAvailability avail = new StudyAvailability();
            avail.setUser(student);
            avail.setDayOfWeek(day);
            avail.setAvailableMinutes(day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY ? 300 : 240);
            avail.setPreferredStartTime(LocalTime.of(17, 0));
            avail.setPreferredEndTime(LocalTime.of(22, 0));
            avail.setActive(true);
            availabilityRepository.save(avail);
        }

        LocalDateTime now = LocalDateTime.now();

        Task t1 = createTask(student, "OS Paging & Virtual Memory Lab", "Implement FIFO and LRU page replacement algorithms in C.",
                "Operating Systems", TaskCategory.LAB_WORK, now.minusHours(5), 120, TaskDifficulty.HARD, TaskStatus.PENDING, null);
        Task t2 = createTask(student, "Graph Algorithms Problem Set 4", "Dijkstra, Bellman-Ford, and topological sort proofs.",
                "Data Structures", TaskCategory.ASSIGNMENT, now.plusHours(14), 150, TaskDifficulty.HARD, TaskStatus.IN_PROGRESS, null);
        Task t3 = createTask(student, "DBMS Midterm Examination", "Review B+ trees, normalization (3NF/BCNF), and ACID properties.",
                "Database Systems", TaskCategory.EXAMINATION, now.plusDays(1).plusHours(6), 180, TaskDifficulty.HARD, TaskStatus.PENDING, null);
        Task t4 = createTask(student, "REST API Architecture Presentation", "Prepare 12 slides on Spring Boot layered architecture.",
                "Software Engineering", TaskCategory.PRESENTATION, now.plusDays(3), 90, TaskDifficulty.MEDIUM, TaskStatus.PENDING, null);
        Task t5 = createTask(student, "TCP Congestion Control Simulation", "Run ns-3 simulations for Reno vs Cubic.",
                "Computer Networks", TaskCategory.PROJECT, now.plusDays(5), 240, TaskDifficulty.MEDIUM, TaskStatus.IN_PROGRESS, null);
        Task t6 = createTask(student, "Dynamic Programming Revision", "Practice knapsack, LCS, and matrix chain multiplication.",
                "Data Structures", TaskCategory.REVISION, now.plusDays(9), 90, TaskDifficulty.EASY, TaskStatus.PENDING, null);

        // Completed tasks across the past 6 days for Weekly Productivity chart
        Task c1 = createTask(student, "ER Diagram & Schema Design", "Designed relational schema for library system.",
                "Database Systems", TaskCategory.ASSIGNMENT, now.minusDays(1), 90, TaskDifficulty.MEDIUM, TaskStatus.COMPLETED, now.minusDays(1));
        Task c2 = createTask(student, "Process Scheduling Lab 2", "Implemented Round Robin scheduler simulation.",
                "Operating Systems", TaskCategory.LAB_WORK, now.minusDays(2), 120, TaskDifficulty.HARD, TaskStatus.COMPLETED, now.minusDays(2));
        Task c3 = createTask(student, "HTTP & DNS Packet Analysis", "Captured and analyzed Wireshark traces.",
                "Computer Networks", TaskCategory.LAB_WORK, now.minusDays(3), 60, TaskDifficulty.EASY, TaskStatus.COMPLETED, now.minusDays(3));
        Task c4 = createTask(student, "UML Sequence Diagrams", "Modeled checkout workflow for campus app.",
                "Software Engineering", TaskCategory.PROJECT, now.minusDays(5), 75, TaskDifficulty.MEDIUM, TaskStatus.COMPLETED, now.minusDays(5));

        List<Task> all = List.of(t1, t2, t3, t4, t5, t6, c1, c2, c3, c4);
        for (Task task : all) {
            priorityService.calculateAndApplyPriority(task, student.getDailyStudyHours(), now);
        }
        taskRepository.saveAll(all);

        // Seed completed study sessions for Analytics (Weekly Productivity & Estimated vs Actual)
        seedSession(student, c1, now.minusDays(1).minusHours(2), 5100L, "Completed schema normalization");
        seedSession(student, c2, now.minusDays(2).minusHours(3), 6600L, "Debugged Round Robin queue");
        seedSession(student, c3, now.minusDays(3).minusHours(1), 3300L, "Wireshark DNS trace lab");
        seedSession(student, t2, now.minusDays(4).minusHours(2), 4500L, "Solved Dijkstra & Bellman-Ford");
        seedSession(student, c4, now.minusDays(5).minusHours(2), 4200L, "Finished sequence diagrams");
        seedSession(student, t3, now.minusHours(4), 3900L, "Reviewed B+ tree indexing");

        // Generate study timetable and notifications for the demo user
        plannerService.generatePlan(student, new PlannerGenerateRequest(LocalDate.now(), 7, null));
        notificationService.generateNotificationsForUser(student);
    }

    private Task createTask(User user, String title, String desc, String subject, TaskCategory cat,
                            LocalDateTime deadline, int estMin, TaskDifficulty diff,
                            TaskStatus status, LocalDateTime completedAt) {
        Task t = new Task();
        t.setUser(user);
        t.setTitle(title);
        t.setDescription(desc);
        t.setSubject(subject);
        t.setCategory(cat);
        t.setDeadline(deadline);
        t.setEstimatedMinutes(estMin);
        t.setDifficulty(diff);
        t.setStatus(status);
        t.setCompletedAt(completedAt);
        return t;
    }

    private void seedSession(User user, Task task, LocalDateTime startedAt, long seconds, String notes) {
        StudySession s = new StudySession();
        s.setUser(user);
        s.setTask(task);
        s.setStartedAt(startedAt);
        s.setLastResumedAt(startedAt);
        s.setEndedAt(startedAt.plusSeconds(seconds));
        s.setAccumulatedSeconds(seconds);
        s.setDurationSeconds(seconds);
        s.setStatus(SessionStatus.COMPLETED);
        s.setNotes(notes);
        sessionRepository.save(s);
    }
}
