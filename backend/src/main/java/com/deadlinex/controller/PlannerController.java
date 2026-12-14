package com.deadlinex.controller;

import com.deadlinex.dto.*;
import com.deadlinex.model.User;
import com.deadlinex.service.AuthService;
import com.deadlinex.service.PlannerService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/planner")
public class PlannerController {

    private final PlannerService plannerService;
    private final AuthService authService;

    public PlannerController(PlannerService plannerService, AuthService authService) {
        this.plannerService = plannerService;
        this.authService = authService;
    }

    @PostMapping("/generate")
    public ResponseEntity<PlannerResponse> generatePlan(
            Authentication authentication,
            @Valid @RequestBody(required = false) PlannerGenerateRequest request) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(plannerService.generatePlan(user, request));
    }

    @GetMapping
    public ResponseEntity<PlannerResponse> getPlan(
            Authentication authentication,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(defaultValue = "7") int days) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(plannerService.getPlan(user, startDate, days));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ScheduledTaskDto> rescheduleSession(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody RescheduleRequest request) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(plannerService.rescheduleSession(user, id, request));
    }

    @PatchMapping("/{id}/toggle-complete")
    public ResponseEntity<ScheduledTaskDto> toggleComplete(
            Authentication authentication,
            @PathVariable Long id) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(plannerService.toggleSessionCompleted(user, id));
    }

    @GetMapping("/availability")
    public ResponseEntity<List<AvailabilityDto>> getAvailability(Authentication authentication) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(plannerService.getAvailability(user));
    }

    @PutMapping("/availability")
    public ResponseEntity<List<AvailabilityDto>> saveAvailability(
            Authentication authentication,
            @Valid @RequestBody List<AvailabilityDto> availability) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(plannerService.saveAvailability(user, availability));
    }
}
