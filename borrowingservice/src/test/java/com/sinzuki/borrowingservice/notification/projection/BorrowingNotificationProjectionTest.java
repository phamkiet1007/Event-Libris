package com.sinzuki.borrowingservice.notification.projection;

import com.sinzuki.borrowingservice.command.event.BorrowingApprovedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingRejectedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingReturnedEvent;
import com.sinzuki.borrowingservice.notification.data.BorrowingNotification;
import com.sinzuki.borrowingservice.notification.data.BorrowingNotificationRepository;
import com.sinzuki.borrowingservice.notification.model.BorrowingNotificationType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BorrowingNotificationProjectionTest {
    private final BorrowingNotificationRepository repository = mock(BorrowingNotificationRepository.class);
    private final BorrowingNotificationProjection projection = new BorrowingNotificationProjection(repository);

    @Test
    void approvedEventCreatesUnreadNotificationForEmployee() {
        projection.on(new BorrowingApprovedEvent("borrow-1", "employee-1", "book-1"));

        BorrowingNotification notification = savedNotification();
        assertEquals("BORROWING_APPROVED:borrow-1", notification.getId());
        assertEquals("employee-1", notification.getEmployeeId());
        assertEquals("book-1", notification.getBookId());
        assertEquals(BorrowingNotificationType.BORROWING_APPROVED, notification.getType());
        assertEquals("Your request to borrow book book-1 was approved.", notification.getMessage());
        assertEquals(false, notification.isRead());
    }

    @Test
    void rejectedEventIncludesRejectionReason() {
        projection.on(new BorrowingRejectedEvent(
                "borrow-1",
                "employee-1",
                "book-1",
                "Employee is not eligible"
        ));

        BorrowingNotification notification = savedNotification();
        assertEquals(BorrowingNotificationType.BORROWING_REJECTED, notification.getType());
        assertEquals(
                "Your request to borrow book book-1 was rejected: Employee is not eligible.",
                notification.getMessage()
        );
    }

    @Test
    void returnedEventCreatesNotificationForEmployee() {
        projection.on(new BorrowingReturnedEvent("borrow-1", "employee-1", "book-1"));

        BorrowingNotification notification = savedNotification();
        assertEquals(BorrowingNotificationType.BORROWING_RETURNED, notification.getType());
        assertEquals("Book book-1 was returned successfully.", notification.getMessage());
    }

    @Test
    void replayedEventDoesNotCreateAnotherNotification() {
        when(repository.existsById("BORROWING_APPROVED:borrow-1")).thenReturn(true);

        projection.on(new BorrowingApprovedEvent("borrow-1", "employee-1", "book-1"));

        verify(repository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void persistenceFailurePropagatesToEventProcessor() {
        when(repository.existsById("BORROWING_APPROVED:borrow-1")).thenReturn(false);
        when(repository.save(any(BorrowingNotification.class)))
                .thenThrow(new IllegalStateException("database unavailable"));

        assertThrows(
                IllegalStateException.class,
                () -> projection.on(new BorrowingApprovedEvent("borrow-1", "employee-1", "book-1"))
        );
    }

    private BorrowingNotification savedNotification() {
        var notification = org.mockito.ArgumentCaptor.forClass(BorrowingNotification.class);
        verify(repository).save(notification.capture());
        verify(repository).existsById(anyString());
        return notification.getValue();
    }
}
