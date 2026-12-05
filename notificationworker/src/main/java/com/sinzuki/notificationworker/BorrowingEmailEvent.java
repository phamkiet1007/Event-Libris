package com.sinzuki.notificationworker;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;

import java.io.IOException;
import java.time.Instant;

record BorrowingEmailEvent(int schemaVersion, String eventId, String eventType, Instant occurredAt,
                           String borrowingId, String employeeId, String bookId) {
    static final String BORROWED_TOPIC = "book-borrowed-topic";
    static final String RETURNED_TOPIC = "book-returned-topic";

    static BorrowingEmailEvent read(ObjectMapper mapper, ConsumerRecord<?, ?> record) {
        if (!(record.value() instanceof String value)) {
            throw new PermanentDeliveryFailure("Missing event payload");
        }
        BorrowingEmailEvent event;
        try {
            event = mapper.readValue(value, BorrowingEmailEvent.class);
        } catch (IOException exception) {
            throw new PermanentDeliveryFailure("Invalid event JSON");
        }

        String expectedType = switch (record.topic()) {
            case BORROWED_TOPIC -> "BookBorrowedEvent";
            case RETURNED_TOPIC -> "BookReturnedEvent";
            default -> "";
        };
        if (event == null || event.schemaVersion != 1 || !expectedType.equals(event.eventType)
                || !validId(event.eventId, 255) || !validId(event.borrowingId, 255)
                || !validId(event.employeeId, 100) || !validId(event.bookId, 255)
                || event.occurredAt == null || !event.borrowingId.equals(record.key())) {
            throw new PermanentDeliveryFailure("Unsupported event schema or routing");
        }
        return event;
    }

    boolean borrowed() {
        return eventType.equals("BookBorrowedEvent");
    }

    private static boolean validId(String id, int maxLength) {
        return id != null && !id.isBlank() && id.length() <= maxLength
                && id.chars().noneMatch(Character::isISOControl);
    }
}
