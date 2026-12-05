package com.sinzuki.borrowingservice.integration.kafka;

import java.time.Instant;

public record BorrowingIntegrationEvent(
        int schemaVersion,
        String eventId,
        String eventType,
        Instant occurredAt,
        String borrowingId,
        String employeeId,
        String bookId
) {
}
