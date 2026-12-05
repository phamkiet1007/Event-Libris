package com.sinzuki.borrowingservice.notification.controller;

import com.sinzuki.borrowingservice.notification.data.BorrowingNotification;
import com.sinzuki.borrowingservice.notification.data.BorrowingNotificationRepository;
import com.sinzuki.borrowingservice.notification.model.BorrowingNotificationResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/notifications")
public class BorrowingNotificationController {
    private final BorrowingNotificationRepository repository;

    public BorrowingNotificationController(BorrowingNotificationRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<BorrowingNotificationResponse> getAll(@AuthenticationPrincipal Jwt jwt) {
        String employeeId = requireEmployeeId(jwt);
        return repository.findAllByEmployeeIdOrderByCreatedAtDesc(employeeId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @PatchMapping("/{notificationId}/read")
    public BorrowingNotificationResponse markRead(
            @PathVariable String notificationId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        String employeeId = requireEmployeeId(jwt);
        BorrowingNotification notification = repository
                .findByIdAndEmployeeId(notificationId, employeeId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Notification not found: " + notificationId
                ));

        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(Instant.now());
            repository.save(notification);
        }
        return toResponse(notification);
    }

    private String requireEmployeeId(Jwt jwt) {
        String employeeId = jwt.getClaimAsString("employeeId");
        if (employeeId == null || employeeId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Token has no employeeId claim");
        }
        return employeeId;
    }

    private BorrowingNotificationResponse toResponse(BorrowingNotification notification) {
        return new BorrowingNotificationResponse(
                notification.getId(),
                notification.getBorrowingId(),
                notification.getBookId(),
                notification.getType(),
                notification.getMessage(),
                notification.getCreatedAt(),
                notification.isRead()
        );
    }
}
