package com.deadlinex.controller;

import com.deadlinex.dto.PagedResponse;
import com.deadlinex.dto.StartSessionRequest;
import com.deadlinex.dto.StudySessionDto;
import com.deadlinex.model.User;
import com.deadlinex.service.AuthService;
import com.deadlinex.service.StudySessionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/sessions")
public class StudySessionController {

    private final StudySessionService sessionService;
    private final AuthService authService;

    public StudySessionController(StudySessionService sessionService, AuthService authService) {
        this.sessionService = sessionService;
        this.authService = authService;
    }

    @GetMapping
    public ResponseEntity<List<StudySessionDto>> listSessions(Authentication authentication) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(sessionService.listSessions(user));
    }

    @GetMapping("/paged")
    public ResponseEntity<PagedResponse<StudySessionDto>> listSessionsPaged(
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(sessionService.listSessionsPaged(user, page, size));
    }

    @GetMapping("/active")
    public ResponseEntity<StudySessionDto> getActiveSession(Authentication authentication) {
        User user = authService.getAuthenticatedUser(authentication);
        StudySessionDto active = sessionService.getActiveSession(user);
        return active != null ? ResponseEntity.ok(active) : ResponseEntity.noContent().build();
    }

    @PostMapping("/start")
    public ResponseEntity<StudySessionDto> startSession(
            Authentication authentication,
            @RequestBody(required = false) StartSessionRequest request) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.status(HttpStatus.CREATED).body(sessionService.startSession(user, request));
    }

    @PatchMapping("/{id}/pause")
    public ResponseEntity<StudySessionDto> pauseSession(Authentication authentication, @PathVariable Long id) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(sessionService.pauseSession(user, id));
    }

    @PatchMapping("/{id}/resume")
    public ResponseEntity<StudySessionDto> resumeSession(Authentication authentication, @PathVariable Long id) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(sessionService.resumeSession(user, id));
    }

    @PatchMapping("/{id}/stop")
    public ResponseEntity<StudySessionDto> stopSession(Authentication authentication, @PathVariable Long id) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(sessionService.stopSession(user, id));
    }
}
