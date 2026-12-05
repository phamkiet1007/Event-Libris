package com.sinzuki.borrowingservice.notification.data;

import com.sinzuki.borrowingservice.notification.model.BorrowingNotificationType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
class BorrowingNotificationRepositoryTest {
    @Autowired
    private BorrowingNotificationRepository repository;

    @Test
    void storesInboxEntriesAndScopesLookupByEmployee() {
        BorrowingNotification notification = new BorrowingNotification(
                "BORROWING_APPROVED:borrow-1",
                "employee-1",
                "borrow-1",
                "book-1",
                BorrowingNotificationType.BORROWING_APPROVED,
                "Your request to borrow book book-1 was approved.",
                Instant.parse("2026-12-05T00:00:00Z"),
                false,
                null
        );
        repository.save(notification);

        assertEquals(1, repository.findAllByEmployeeIdOrderByCreatedAtDesc("employee-1").size());
        assertTrue(repository.findByIdAndEmployeeId(notification.getId(), "employee-2").isEmpty());
    }
}
