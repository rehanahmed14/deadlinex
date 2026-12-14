package com.deadlinex.service;

import com.deadlinex.dto.*;
import com.deadlinex.exception.BadRequestException;
import com.deadlinex.exception.ResourceNotFoundException;
import com.deadlinex.model.ScheduledTask;
import com.deadlinex.model.StudyAvailability;
import com.deadlinex.model.Task;
import com.deadlinex.model.User;
import com.deadlinex.model.enums.TaskStatus;
import com.deadlinex.repository.ScheduledTaskRepository;
import com.deadlinex.repository.StudyAvailabilityRepository;
import com.deadlinex.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

@Service
public class PlannerService {

    private static final int MAX_BLOCK_MINUTES = 120;

    private final ScheduledTaskRepository scheduledTaskRepository;
    private final StudyAvailabilityRepository availabilityRepository;
    private final TaskRepository taskRepository;
    private final PriorityService priorityService;
    private final TaskService taskService;

    public PlannerService(ScheduledTaskRepository scheduledTaskRepository,
                          StudyAvailabilityRepository availabilityRepository,
                          TaskRepository taskRepository,
                          PriorityService priorityService,
                          TaskService taskService) {
        this.scheduledTaskRepository = scheduledTaskRepository;
        this.availabilityRepository = availabilityRepository;
        this.taskRepository = taskRepository;
        this.priorityService = priorityService;
        this.taskService = taskService;
    }

    @Transactional
    public PlannerResponse generatePlan(User user, PlannerGenerateRequest request) {
        LocalDate startDate = (request != null && request.startDate() != null)
                ? request.startDate()
                : LocalDate.now();
        int days = (request != null && request.days() != null) ? request.days() : 7;
        LocalDate endDate = startDate.plusDays(days - 1L);

        // Remove previous auto-generated sessions in this window; preserve manual reschedules
        scheduledTaskRepository.deleteByUserIdAndScheduledDateBetweenAndManuallyRescheduledFalse(
                user.getId(), startDate, endDate);

        List<ScheduledTask> existingManual = scheduledTaskRepository
                .findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscStartTimeAsc(
                        user.getId(), startDate, endDate);

        Map<DayOfWeek, StudyAvailability> availabilityMap = loadAvailabilityMap(user);

        // Refresh priorities for all non-completed tasks
        List<Task> pendingTasks = taskRepository.findByUserIdAndStatusNotOrderByPriorityScoreDescDeadlineAsc(
                user.getId(), TaskStatus.COMPLETED);
        for (Task task : pendingTasks) {
            priorityService.calculateAndApplyPriority(task, user.getDailyStudyHours());
        }
        taskRepository.saveAll(pendingTasks);

        pendingTasks.sort(Comparator.comparing(Task::getPriorityScore, Comparator.reverseOrder())
                .thenComparing(Task::getDeadline));

        // Track remaining minutes needed per task (subtracting any manually rescheduled minutes)
        Map<Long, Integer> remainingTaskMinutes = new LinkedHashMap<>();
        for (Task t : pendingTasks) {
            int est = t.getEstimatedMinutes() != null ? t.getEstimatedMinutes() : 60;
            remainingTaskMinutes.put(t.getId(), est);
        }
        for (ScheduledTask manual : existingManual) {
            remainingTaskMinutes.computeIfPresent(manual.getTask().getId(),
                    (id, rem) -> Math.max(0, rem - manual.getAllocatedMinutes()));
        }

        // Track per-day occupied intervals & remaining capacity
        Map<LocalDate, List<TimeSlot>> occupiedByDay = new HashMap<>();
        Map<LocalDate, Integer> remainingDayCapacity = new LinkedHashMap<>();
        int totalAvailableMinutes = 0;

        for (int i = 0; i < days; i++) {
            LocalDate date = startDate.plusDays(i);
            occupiedByDay.put(date, new ArrayList<>());
            int dayCap = resolveDailyCapacityMinutes(user, availabilityMap, date, request);
            for (ScheduledTask manual : existingManual) {
                if (manual.getScheduledDate().equals(date)) {
                    occupiedByDay.get(date).add(new TimeSlot(manual.getStartTime(), manual.getEndTime()));
                    dayCap = Math.max(0, dayCap - manual.getAllocatedMinutes());
                }
            }
            remainingDayCapacity.put(date, dayCap);
            totalAvailableMinutes += dayCap;
        }

        List<ScheduledTask> newlyScheduled = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        for (Task task : pendingTasks) {
            int needed = remainingTaskMinutes.getOrDefault(task.getId(), 0);
            if (needed <= 0) {
                continue;
            }

            LocalDate deadlineDate = task.getDeadline().toLocalDate();

            for (int i = 0; i < days && needed > 0; i++) {
                LocalDate date = startDate.plusDays(i);
                while (needed > 0 && remainingDayCapacity.getOrDefault(date, 0) > 0) {
                    int dayCap = remainingDayCapacity.get(date);
                    StudyAvailability dayAvail = availabilityMap.get(date.getDayOfWeek());
                    LocalTime windowStart = (dayAvail != null && dayAvail.getPreferredStartTime() != null)
                            ? dayAvail.getPreferredStartTime() : LocalTime.of(17, 0);
                    LocalTime windowEnd = (dayAvail != null && dayAvail.getPreferredEndTime() != null)
                            ? dayAvail.getPreferredEndTime() : LocalTime.of(22, 0);

                    if (!windowEnd.isAfter(windowStart)) {
                        windowEnd = windowStart.plusHours(5);
                    }

                    int chunk = Math.min(needed, Math.min(dayCap, MAX_BLOCK_MINUTES));
                    TimeSlot freeSlot = findNextFreeSlot(occupiedByDay.get(date), windowStart, windowEnd, chunk);

                    // If preferred window is tight, allow extending up to 23:59 while still respecting dayCap
                    if (freeSlot == null) {
                        freeSlot = findNextFreeSlot(occupiedByDay.get(date), LocalTime.of(8, 0), LocalTime.of(23, 59), chunk);
                    }

                    if (freeSlot == null) {
                        break;
                    }

                    ScheduledTask st = new ScheduledTask();
                    st.setUser(user);
                    st.setTask(task);
                    st.setScheduledDate(date);
                    st.setStartTime(freeSlot.start());
                    st.setEndTime(freeSlot.end());
                    st.setAllocatedMinutes(chunk);
                    st.setCompleted(false);
                    st.setManuallyRescheduled(false);
                    newlyScheduled.add(st);

                    // Reserve a 15-minute break after each block when placing another block on the same day
                    LocalTime breakEnd = freeSlot.end().plusMinutes(15);
                    if (breakEnd.isAfter(freeSlot.end())) {
                        occupiedByDay.get(date).add(new TimeSlot(freeSlot.start(), breakEnd));
                    } else {
                        occupiedByDay.get(date).add(freeSlot);
                    }
                    remainingDayCapacity.put(date, dayCap - chunk);
                    needed -= chunk;
                }
            }

            remainingTaskMinutes.put(task.getId(), needed);
            if (needed > 0) {
                if (!deadlineDate.isAfter(endDate)) {
                    warnings.add(String.format(
                            "Insufficient study hours for '%s' (%s): %d min remaining unscheduled before deadline.",
                            task.getTitle(), task.getSubject(), needed));
                } else {
                    warnings.add(String.format(
                            "'%s' has %d min unallocated in the current %d-day window.",
                            task.getTitle(), needed, days));
                }
            }
        }

        scheduledTaskRepository.saveAll(newlyScheduled);

        List<ScheduledTask> allSessions = scheduledTaskRepository
                .findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscStartTimeAsc(
                        user.getId(), startDate, endDate);

        List<TaskResponse> unallocatedTasks = pendingTasks.stream()
                .filter(t -> remainingTaskMinutes.getOrDefault(t.getId(), 0) > 0)
                .map(taskService::toResponse)
                .toList();

        int totalScheduledMinutes = allSessions.stream().mapToInt(ScheduledTask::getAllocatedMinutes).sum();

        return new PlannerResponse(
                allSessions.stream().map(this::toDto).toList(),
                unallocatedTasks,
                warnings,
                totalScheduledMinutes,
                totalAvailableMinutes
        );
    }

    @Transactional(readOnly = true)
    public PlannerResponse getPlan(User user, LocalDate startDate, int days) {
        LocalDate start = startDate != null ? startDate : LocalDate.now();
        LocalDate end = start.plusDays(Math.max(1, days) - 1L);

        List<ScheduledTask> sessions = scheduledTaskRepository
                .findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscStartTimeAsc(
                        user.getId(), start, end);

        Set<Long> scheduledTaskIds = new HashSet<>();
        for (ScheduledTask s : sessions) {
            scheduledTaskIds.add(s.getTask().getId());
        }

        List<Task> pending = taskRepository.findByUserIdAndStatusNotOrderByPriorityScoreDescDeadlineAsc(
                user.getId(), TaskStatus.COMPLETED);
        List<TaskResponse> unallocated = pending.stream()
                .filter(t -> !scheduledTaskIds.contains(t.getId()))
                .map(taskService::toResponse)
                .toList();

        Map<DayOfWeek, StudyAvailability> availabilityMap = loadAvailabilityMap(user);
        int totalAvailable = 0;
        for (int i = 0; i < Math.max(1, days); i++) {
            totalAvailable += resolveDailyCapacityMinutes(user, availabilityMap, start.plusDays(i), null);
        }

        int totalScheduled = sessions.stream().mapToInt(ScheduledTask::getAllocatedMinutes).sum();
        List<String> warnings = new ArrayList<>();
        if (!unallocated.isEmpty()) {
            warnings.add(unallocated.size() + " pending task(s) are not yet scheduled in this window.");
        }

        return new PlannerResponse(
                sessions.stream().map(this::toDto).toList(),
                unallocated,
                warnings,
                totalScheduled,
                totalAvailable
        );
    }

    @Transactional
    public ScheduledTaskDto rescheduleSession(User user, Long scheduledId, RescheduleRequest request) {
        ScheduledTask session = scheduledTaskRepository.findByIdAndUserId(scheduledId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Scheduled session not found"));

        if (!request.endTime().isAfter(request.startTime())) {
            throw new BadRequestException("End time must be after start time");
        }

        List<ScheduledTask> sameDaySessions = scheduledTaskRepository
                .findByUserIdAndScheduledDateOrderByStartTimeAsc(user.getId(), request.scheduledDate());

        for (ScheduledTask other : sameDaySessions) {
            if (!other.getId().equals(scheduledId) && overlaps(request.startTime(), request.endTime(),
                    other.getStartTime(), other.getEndTime())) {
                throw new BadRequestException(String.format(
                        "Time slot overlaps with '%s' (%s - %s)",
                        other.getTask().getTitle(), other.getStartTime(), other.getEndTime()));
            }
        }

        int minutes = (int) Duration.between(request.startTime(), request.endTime()).toMinutes();
        session.setScheduledDate(request.scheduledDate());
        session.setStartTime(request.startTime());
        session.setEndTime(request.endTime());
        session.setAllocatedMinutes(minutes);
        session.setManuallyRescheduled(true);

        return toDto(scheduledTaskRepository.save(session));
    }

    @Transactional
    public ScheduledTaskDto toggleSessionCompleted(User user, Long scheduledId) {
        ScheduledTask session = scheduledTaskRepository.findByIdAndUserId(scheduledId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Scheduled session not found"));
        session.setCompleted(!Boolean.TRUE.equals(session.getCompleted()));
        return toDto(scheduledTaskRepository.save(session));
    }

    @Transactional(readOnly = true)
    public List<AvailabilityDto> getAvailability(User user) {
        Map<DayOfWeek, StudyAvailability> map = loadAvailabilityMap(user);
        List<AvailabilityDto> result = new ArrayList<>();
        for (DayOfWeek day : DayOfWeek.values()) {
            StudyAvailability a = map.get(day);
            if (a != null) {
                result.add(new AvailabilityDto(
                        a.getDayOfWeek(), a.getAvailableMinutes(),
                        a.getPreferredStartTime(), a.getPreferredEndTime(), a.getActive()));
            } else {
                result.add(new AvailabilityDto(
                        day, (int) Math.round(user.getDailyStudyHours() * 60),
                        LocalTime.of(17, 0), LocalTime.of(22, 0), true));
            }
        }
        return result;
    }

    @Transactional
    public List<AvailabilityDto> saveAvailability(User user, List<AvailabilityDto> dtos) {
        for (AvailabilityDto dto : dtos) {
            StudyAvailability entity = availabilityRepository
                    .findByUserIdAndDayOfWeek(user.getId(), dto.dayOfWeek())
                    .orElseGet(() -> {
                        StudyAvailability sa = new StudyAvailability();
                        sa.setUser(user);
                        sa.setDayOfWeek(dto.dayOfWeek());
                        return sa;
                    });
            entity.setAvailableMinutes(dto.availableMinutes());
            entity.setPreferredStartTime(dto.preferredStartTime());
            entity.setPreferredEndTime(dto.preferredEndTime());
            entity.setActive(dto.active());
            availabilityRepository.save(entity);
        }
        return getAvailability(user);
    }

    private Map<DayOfWeek, StudyAvailability> loadAvailabilityMap(User user) {
        Map<DayOfWeek, StudyAvailability> map = new EnumMap<>(DayOfWeek.class);
        for (StudyAvailability sa : availabilityRepository.findByUserIdOrderByDayOfWeekAsc(user.getId())) {
            map.put(sa.getDayOfWeek(), sa);
        }
        return map;
    }

    private int resolveDailyCapacityMinutes(User user,
                                            Map<DayOfWeek, StudyAvailability> availabilityMap,
                                            LocalDate date,
                                            PlannerGenerateRequest request) {
        if (request != null && request.overrideDailyHours() != null && request.overrideDailyHours() > 0) {
            return (int) Math.round(request.overrideDailyHours() * 60.0);
        }
        StudyAvailability avail = availabilityMap.get(date.getDayOfWeek());
        if (avail != null) {
            return Boolean.TRUE.equals(avail.getActive()) ? avail.getAvailableMinutes() : 0;
        }
        return (int) Math.round((user.getDailyStudyHours() != null ? user.getDailyStudyHours() : 4.0) * 60.0);
    }

    private TimeSlot findNextFreeSlot(List<TimeSlot> occupied,
                                      LocalTime windowStart,
                                      LocalTime windowEnd,
                                      int durationMinutes) {
        LocalTime candidate = windowStart;
        List<TimeSlot> sorted = occupied.stream()
                .sorted(Comparator.comparing(TimeSlot::start))
                .toList();

        while (!candidate.plusMinutes(durationMinutes).isAfter(windowEnd)) {
            LocalTime candidateEnd = candidate.plusMinutes(durationMinutes);
            boolean conflict = false;
            for (TimeSlot slot : sorted) {
                if (overlaps(candidate, candidateEnd, slot.start(), slot.end())) {
                    candidate = slot.end();
                    conflict = true;
                    break;
                }
            }
            if (!conflict) {
                return new TimeSlot(candidate, candidateEnd);
            }
        }
        return null;
    }

    private boolean overlaps(LocalTime s1, LocalTime e1, LocalTime s2, LocalTime e2) {
        return s1.isBefore(e2) && s2.isBefore(e1);
    }

    public ScheduledTaskDto toDto(ScheduledTask st) {
        Task t = st.getTask();
        return new ScheduledTaskDto(
                st.getId(),
                t.getId(),
                t.getTitle(),
                t.getSubject(),
                t.getPriorityLevel(),
                t.getDeadline(),
                st.getScheduledDate(),
                st.getStartTime(),
                st.getEndTime(),
                st.getAllocatedMinutes(),
                st.getCompleted(),
                st.getManuallyRescheduled()
        );
    }

    private record TimeSlot(LocalTime start, LocalTime end) {}
}
