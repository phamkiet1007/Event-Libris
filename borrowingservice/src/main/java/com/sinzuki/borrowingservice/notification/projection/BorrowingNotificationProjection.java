package com.sinzuki.borrowingservice.notification.projection;

import com.sinzuki.borrowingservice.command.event.BorrowingApprovedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingRejectedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingReturnedEvent;
import com.sinzuki.borrowingservice.notification.data.BorrowingNotification;
import com.sinzuki.borrowingservice.notification.data.BorrowingNotificationRepository;
import com.sinzuki.borrowingservice.notification.model.BorrowingNotificationType;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
@ProcessingGroup(BorrowingNotificationProcessingConfiguration.PROCESSING_GROUP)
public class BorrowingNotificationProjection {
    private final BorrowingNotificationRepository repository;

    public BorrowingNotificationProjection(BorrowingNotificationRepository repository) {
        this.repository = repository;
    }

    @EventHandler
    public void on(BorrowingApprovedEvent event) {
        create(
                BorrowingNotificationType.BORROWING_APPROVED,
                event.getBorrowingId(),
                event.getEmployeeId(),
                event.getBookId(),
                "Your request to borrow book " + event.getBookId() + " was approved."
        );
    }

    @EventHandler
    public void on(BorrowingRejectedEvent event) {
        String reason = event.getReason() == null || event.getReason().isBlank()
                ? ""
                : ": " + event.getReason();
        create(
                BorrowingNotificationType.BORROWING_REJECTED,
                event.getBorrowingId(),
                event.getEmployeeId(),
                event.getBookId(),
                "Your request to borrow book " + event.getBookId() + " was rejected" + reason + "."
        );
    }

    @EventHandler
    public void on(BorrowingReturnedEvent event) {
        create(
                BorrowingNotificationType.BORROWING_RETURNED,
                event.getBorrowingId(),
                event.getEmployeeId(),
                event.getBookId(),
                "Book " + event.getBookId() + " was returned successfully."
        );
    }

    private void create(
            BorrowingNotificationType type,
            String borrowingId,
            String employeeId,
            String bookId,
            String message
    ) {
        String notificationId = type.name() + ":" + borrowingId;
        if (repository.existsById(notificationId)) {
            return;
        }

        repository.save(new BorrowingNotification(
                notificationId,
                employeeId,
                borrowingId,
                bookId,
                type,
                message,
                Instant.now(),
                false,
                null
        ));
    }
}
