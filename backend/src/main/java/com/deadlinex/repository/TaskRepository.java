package com.deadlinex.repository;

import com.deadlinex.model.Task;
import com.deadlinex.model.enums.TaskCategory;
import com.deadlinex.model.enums.TaskStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findByUserIdOrderByPriorityScoreDescDeadlineAsc(Long userId);

    List<Task> findByUserIdOrderByDeadlineAsc(Long userId);

    List<Task> findByUserIdAndStatusNotOrderByPriorityScoreDescDeadlineAsc(Long userId, TaskStatus status);

    Optional<Task> findByIdAndUserId(Long id, Long userId);

    @Query("""
        SELECT t FROM Task t
        WHERE t.user.id = :userId
          AND (:subject IS NULL OR LOWER(t.subject) = LOWER(:subject))
          AND (:category IS NULL OR t.category = :category)
          AND (:status IS NULL OR t.status = :status)
          AND (:query IS NULL OR LOWER(t.title) LIKE LOWER(CONCAT('%', :query, '%'))
               OR LOWER(t.subject) LIKE LOWER(CONCAT('%', :query, '%'))
               OR LOWER(COALESCE(t.description, '')) LIKE LOWER(CONCAT('%', :query, '%')))
        ORDER BY t.deadline ASC
        """)
    List<Task> searchAndFilterByDeadline(
            @Param("userId") Long userId,
            @Param("query") String query,
            @Param("subject") String subject,
            @Param("category") TaskCategory category,
            @Param("status") TaskStatus status);

    @Query("""
        SELECT t FROM Task t
        WHERE t.user.id = :userId
          AND (:subject IS NULL OR LOWER(t.subject) = LOWER(:subject))
          AND (:category IS NULL OR t.category = :category)
          AND (:status IS NULL OR t.status = :status)
          AND (:query IS NULL OR LOWER(t.title) LIKE LOWER(CONCAT('%', :query, '%'))
               OR LOWER(t.subject) LIKE LOWER(CONCAT('%', :query, '%'))
               OR LOWER(COALESCE(t.description, '')) LIKE LOWER(CONCAT('%', :query, '%')))
        """)
    Page<Task> searchAndFilterPaged(
            @Param("userId") Long userId,
            @Param("query") String query,
            @Param("subject") String subject,
            @Param("category") TaskCategory category,
            @Param("status") TaskStatus status,
            Pageable pageable);

    List<Task> findByStatusNotAndDeadlineBefore(TaskStatus status, LocalDateTime deadline);

    List<Task> findByStatusNotAndDeadlineBetween(TaskStatus status, LocalDateTime start, LocalDateTime end);

    long countByUserId(Long userId);

    long countByUserIdAndStatus(Long userId, TaskStatus status);

    long countByUserIdAndStatusNotAndDeadlineBefore(Long userId, TaskStatus status, LocalDateTime now);
}
