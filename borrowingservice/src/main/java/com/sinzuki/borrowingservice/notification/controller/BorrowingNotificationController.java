package com.sinzuki.borrowingservice.notification.controller;

import com.sinzuki.commonservice.model.ErrorMessage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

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

@ApiResponse(responseCode = "401", description = "Missing or invalid bearer token", content = @Content)
@ApiResponse(responseCode = "403", description = "Insufficient role or required identity claim", content = @Content)
@RestController
@RequestMapping("/api/v1/notifications")
public class BorrowingNotificationController {
    private final BorrowingNotificationRepository repository;

    public BorrowingNotificationController(BorrowingNotificationRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    @Operation(summary = "List borrowing notifications", description = "USER or ADMIN. The signed employeeId claim identifies the inbox.")
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    public List<BorrowingNotificationResponse> getAll(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        String employeeId = requireEmployeeId(jwt);
        return repository.findAllByEmployeeIdOrderByCreatedAtDesc(employeeId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @PatchMapping("/{notificationId}/read")
    @Operation(summary = "Mark a notification as read", description = "USER or ADMIN. The signed employeeId claim identifies the inbox.")
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Notification absent from the caller’s inbox",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorMessage.class)))
    public BorrowingNotificationResponse markRead(
            @PathVariable String notificationId,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt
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
