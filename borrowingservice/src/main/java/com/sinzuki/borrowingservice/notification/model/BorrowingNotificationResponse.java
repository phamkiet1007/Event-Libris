package com.sinzuki.borrowingservice.notification.model;

import java.time.Instant;

public record BorrowingNotificationResponse(
        String id,
        String borrowingId,
        String bookId,
        BorrowingNotificationType type,
        String message,
        Instant createdAt,
        boolean read
) {
}
