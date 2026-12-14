package com.deadlinex.controller;

import com.deadlinex.dto.PagedResponse;
import com.deadlinex.dto.TaskRequest;
import com.deadlinex.dto.TaskResponse;
import com.deadlinex.dto.TaskStatusRequest;
import com.deadlinex.model.User;
import com.deadlinex.model.enums.TaskCategory;
import com.deadlinex.model.enums.TaskStatus;
import com.deadlinex.service.AuthService;
import com.deadlinex.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final TaskService taskService;
    private final AuthService authService;

    public TaskController(TaskService taskService, AuthService authService) {
        this.taskService = taskService;
        this.authService = authService;
    }

    @GetMapping
    public ResponseEntity<List<TaskResponse>> listTasks(
            Authentication authentication,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String subject,
            @RequestParam(required = false) TaskCategory category,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(defaultValue = "deadline") String sortBy) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(taskService.listTasks(user, query, subject, category, status, sortBy));
    }

    @GetMapping("/paged")
    public ResponseEntity<PagedResponse<TaskResponse>> listTasksPaged(
            Authentication authentication,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String subject,
            @RequestParam(required = false) TaskCategory category,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(defaultValue = "priority") String sortBy,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(taskService.listTasksPaged(user, query, subject, category, status, sortBy, page, size));
    }

    @GetMapping("/priority")
    public ResponseEntity<List<TaskResponse>> getPriorityTasks(Authentication authentication) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(taskService.getPrioritizedPendingTasks(user));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TaskResponse> getTask(Authentication authentication, @PathVariable Long id) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(taskService.getTask(user, id));
    }

    @PostMapping
    public ResponseEntity<TaskResponse> createTask(Authentication authentication,
                                                   @Valid @RequestBody TaskRequest request) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.status(HttpStatus.CREATED).body(taskService.createTask(user, request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TaskResponse> updateTask(Authentication authentication,
                                                   @PathVariable Long id,
                                                   @Valid @RequestBody TaskRequest request) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(taskService.updateTask(user, id, request));
    }

    @PatchMapping("/{id}/complete")
    public ResponseEntity<TaskResponse> completeTask(Authentication authentication, @PathVariable Long id) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(taskService.markComplete(user, id));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<TaskResponse> updateStatus(Authentication authentication,
                                                     @PathVariable Long id,
                                                     @Valid @RequestBody TaskStatusRequest request) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(taskService.updateStatus(user, id, request.status()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTask(Authentication authentication, @PathVariable Long id) {
        User user = authService.getAuthenticatedUser(authentication);
        taskService.deleteTask(user, id);
        return ResponseEntity.noContent().build();
    }
}
