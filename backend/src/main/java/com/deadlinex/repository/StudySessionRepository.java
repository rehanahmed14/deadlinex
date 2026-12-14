package com.deadlinex.repository;

import com.deadlinex.model.StudySession;
import com.deadlinex.model.enums.SessionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface StudySessionRepository extends JpaRepository<StudySession, Long> {
    List<StudySession> findByUserIdOrderByStartedAtDesc(Long userId);
    Page<StudySession> findByUserIdOrderByStartedAtDesc(Long userId, Pageable pageable);
    List<StudySession> findByUserIdAndStatusIn(Long userId, List<SessionStatus> statuses);
    Optional<StudySession> findByIdAndUserId(Long id, Long userId);
    List<StudySession> findByTaskIdAndUserId(Long taskId, Long userId);
    void deleteByTaskId(Long taskId);
}
