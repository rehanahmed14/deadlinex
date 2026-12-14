package com.deadlinex.controller;

import com.deadlinex.dto.NotificationDto;
import com.deadlinex.dto.PagedResponse;
import com.deadlinex.model.User;
import com.deadlinex.service.AuthService;
import com.deadlinex.service.NotificationService;
import com.deadlinex.service.WhatsAppService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final AuthService authService;
    private final WhatsAppService whatsAppService;

    public NotificationController(NotificationService notificationService,
                                  AuthService authService,
                                  WhatsAppService whatsAppService) {
        this.notificationService = notificationService;
        this.authService = authService;
        this.whatsAppService = whatsAppService;
    }

    @GetMapping
    public ResponseEntity<List<NotificationDto>> listNotifications(Authentication authentication) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(notificationService.getUserNotifications(user));
    }

    @GetMapping("/paged")
    public ResponseEntity<PagedResponse<NotificationDto>> listNotificationsPaged(
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(notificationService.getUserNotificationsPaged(user, page, size));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<Map<String, Long>> getUnreadCount(Authentication authentication) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(Map.of("unreadCount", notificationService.getUnreadCount(user)));
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<NotificationDto> markAsRead(Authentication authentication, @PathVariable Long id) {
        User user = authService.getAuthenticatedUser(authentication);
        return ResponseEntity.ok(notificationService.markAsRead(user, id));
    }

    @PatchMapping("/read-all")
    public ResponseEntity<Void> markAllAsRead(Authentication authentication) {
        User user = authService.getAuthenticatedUser(authentication);
        notificationService.markAllAsRead(user);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/test-whatsapp")
    public ResponseEntity<Map<String, String>> sendTestWhatsApp(Authentication authentication) {
        User user = authService.getAuthenticatedUser(authentication);
        String status = whatsAppService.sendTestMessage(user);
        return ResponseEntity.ok(Map.of("message", status));
    }
}
