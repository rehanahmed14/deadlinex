package com.deadlinex.repository;

import com.deadlinex.model.ScheduledTask;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ScheduledTaskRepository extends JpaRepository<ScheduledTask, Long> {
    List<ScheduledTask> findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscStartTimeAsc(
            Long userId, LocalDate start, LocalDate end);
    List<ScheduledTask> findByUserIdAndScheduledDateOrderByStartTimeAsc(Long userId, LocalDate date);
    Optional<ScheduledTask> findByIdAndUserId(Long id, Long userId);
    void deleteByUserIdAndScheduledDateBetweenAndManuallyRescheduledFalse(
            Long userId, LocalDate start, LocalDate end);
    void deleteByTaskId(Long taskId);
}
