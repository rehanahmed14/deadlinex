package com.deadlinex.service;

import com.deadlinex.dto.PagedResponse;
import com.deadlinex.dto.StartSessionRequest;
import com.deadlinex.dto.StudySessionDto;
import com.deadlinex.exception.BadRequestException;
import com.deadlinex.exception.ResourceNotFoundException;
import com.deadlinex.model.StudySession;
import com.deadlinex.model.Task;
import com.deadlinex.model.User;
import com.deadlinex.model.enums.SessionStatus;
import com.deadlinex.repository.StudySessionRepository;
import com.deadlinex.repository.TaskRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class StudySessionService {

    private final StudySessionRepository sessionRepository;
    private final TaskRepository taskRepository;

    public StudySessionService(StudySessionRepository sessionRepository,
                               TaskRepository taskRepository) {
        this.sessionRepository = sessionRepository;
        this.taskRepository = taskRepository;
    }

    @Transactional
    public StudySessionDto startSession(User user, StartSessionRequest request) {
        List<StudySession> active = sessionRepository.findByUserIdAndStatusIn(
                user.getId(), List.of(SessionStatus.RUNNING, SessionStatus.PAUSED));
        if (!active.isEmpty()) {
            throw new BadRequestException("You already have an active study session. Please stop it before starting a new one.");
        }

        Task task = null;
        if (request != null && request.taskId() != null) {
            task = taskRepository.findByIdAndUserId(request.taskId(), user.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
        }

        LocalDateTime now = LocalDateTime.now();
        StudySession session = new StudySession();
        session.setUser(user);
        session.setTask(task);
        session.setStartedAt(now);
        session.setLastResumedAt(now);
        session.setAccumulatedSeconds(0L);
        session.setDurationSeconds(0L);
        session.setStatus(SessionStatus.RUNNING);
        session.setNotes(request != null ? request.notes() : null);

        return toDto(sessionRepository.save(session));
    }

    @Transactional
    public StudySessionDto pauseSession(User user, Long sessionId) {
        StudySession session = getOwnedSession(user.getId(), sessionId);
        if (session.getStatus() != SessionStatus.RUNNING) {
            throw new BadRequestException("Only a running session can be paused");
        }
        LocalDateTime now = LocalDateTime.now();
        long elapsed = Duration.between(session.getLastResumedAt(), now).getSeconds();
        session.setAccumulatedSeconds(session.getAccumulatedSeconds() + Math.max(0L, elapsed));
        session.setDurationSeconds(session.getAccumulatedSeconds());
        session.setPausedAt(now);
        session.setStatus(SessionStatus.PAUSED);

        return toDto(sessionRepository.save(session));
    }

    @Transactional
    public StudySessionDto resumeSession(User user, Long sessionId) {
        StudySession session = getOwnedSession(user.getId(), sessionId);
        if (session.getStatus() != SessionStatus.PAUSED) {
            throw new BadRequestException("Only a paused session can be resumed");
        }
        session.setLastResumedAt(LocalDateTime.now());
        session.setPausedAt(null);
        session.setStatus(SessionStatus.RUNNING);

        return toDto(sessionRepository.save(session));
    }

    @Transactional
    public StudySessionDto stopSession(User user, Long sessionId) {
        StudySession session = getOwnedSession(user.getId(), sessionId);
        if (session.getStatus() == SessionStatus.COMPLETED) {
            return toDto(session);
        }
        LocalDateTime now = LocalDateTime.now();
        long total = session.getAccumulatedSeconds();
        if (session.getStatus() == SessionStatus.RUNNING && session.getLastResumedAt() != null) {
            total += Math.max(0L, Duration.between(session.getLastResumedAt(), now).getSeconds());
        }
        session.setAccumulatedSeconds(total);
        session.setDurationSeconds(total);
        session.setEndedAt(now);
        session.setStatus(SessionStatus.COMPLETED);

        return toDto(sessionRepository.save(session));
    }

    @Transactional(readOnly = true)
    public List<StudySessionDto> listSessions(User user) {
        return sessionRepository.findByUserIdOrderByStartedAtDesc(user.getId())
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public PagedResponse<StudySessionDto> listSessionsPaged(User user, int page, int size) {
        Page<StudySession> result = sessionRepository.findByUserIdOrderByStartedAtDesc(
                user.getId(), PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size))));
        return PagedResponse.from(result.map(this::toDto));
    }

    @Transactional(readOnly = true)
    public StudySessionDto getActiveSession(User user) {
        return sessionRepository.findByUserIdAndStatusIn(
                        user.getId(), List.of(SessionStatus.RUNNING, SessionStatus.PAUSED))
                .stream()
                .findFirst()
                .map(this::toDto)
                .orElse(null);
    }

    private StudySession getOwnedSession(Long userId, Long sessionId) {
        return sessionRepository.findByIdAndUserId(sessionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Study session not found"));
    }

    private StudySessionDto toDto(StudySession s) {
        long liveDuration = s.getDurationSeconds();
        if (s.getStatus() == SessionStatus.RUNNING && s.getLastResumedAt() != null) {
            liveDuration = s.getAccumulatedSeconds()
                    + Math.max(0L, Duration.between(s.getLastResumedAt(), LocalDateTime.now()).getSeconds());
        }
        return new StudySessionDto(
                s.getId(),
                s.getTask() != null ? s.getTask().getId() : null,
                s.getTask() != null ? s.getTask().getTitle() : "General Study",
                s.getTask() != null ? s.getTask().getSubject() : null,
                s.getStartedAt(),
                s.getPausedAt(),
                s.getEndedAt(),
                liveDuration,
                s.getAccumulatedSeconds(),
                s.getStatus(),
                s.getNotes()
        );
    }
}
