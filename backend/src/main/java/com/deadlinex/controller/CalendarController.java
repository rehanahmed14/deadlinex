package com.deadlinex.controller;

import com.deadlinex.dto.CalendarEventDto;
import com.deadlinex.model.User;
import com.deadlinex.service.AuthService;
import com.deadlinex.service.CalendarService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/calendar")
public class CalendarController {

    private final CalendarService calendarService;
    private final AuthService authService;

    public CalendarController(CalendarService calendarService, AuthService authService) {
        this.calendarService = calendarService;
        this.authService = authService;
    }

    @GetMapping
    public ResponseEntity<List<CalendarEventDto>> getEvents(Authentication authentication) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(calendarService.getCalendarEvents(user));
    }
}
