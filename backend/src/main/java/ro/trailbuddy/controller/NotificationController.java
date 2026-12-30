package ro.trailbuddy.controller;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ro.trailbuddy.dto.UserDtos.NotificationsDto;
import ro.trailbuddy.security.AuthUser;
import ro.trailbuddy.service.NotificationService;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
class NotificationController {
    private final NotificationService notifications;

    @GetMapping
    NotificationsDto list(@AuthenticationPrincipal AuthUser me,
                          @RequestParam(defaultValue = "0") @Min(0) int page,
                          @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return notifications.list(me, page, size);
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void read(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        notifications.markRead(me, id);
    }

    @PostMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void readAll(@AuthenticationPrincipal AuthUser me) {
        notifications.markAllRead(me);
    }
}
