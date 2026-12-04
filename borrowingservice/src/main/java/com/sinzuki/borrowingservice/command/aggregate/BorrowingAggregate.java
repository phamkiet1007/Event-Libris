package com.sinzuki.borrowingservice.command.aggregate;

import com.sinzuki.borrowingservice.command.CompleteBorrowingCommand;
import com.sinzuki.borrowingservice.command.CompleteReturnCommand;
import com.sinzuki.borrowingservice.command.CheckBorrowingPendingCommand;
import com.sinzuki.borrowingservice.command.RejectBorrowingCommand;
import com.sinzuki.borrowingservice.command.RequestReturnCommand;
import com.sinzuki.borrowingservice.command.StartBorrowingCommand;
import com.sinzuki.borrowingservice.command.event.BorrowingApprovedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingRejectedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingRequestedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingReturnRequestedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingReturnedEvent;
import com.sinzuki.borrowingservice.domain.BorrowingStatus;
import lombok.NoArgsConstructor;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

@Aggregate
@NoArgsConstructor
public class BorrowingAggregate {
    @AggregateIdentifier
    private String id;

    private String employeeId;

    private String bookId;

    private BorrowingStatus status;

    @CommandHandler
    public BorrowingAggregate(StartBorrowingCommand command) {
        requireText(command.getBorrowingId(), "borrowingId");
        requireText(command.getEmployeeId(), "employeeId");
        requireText(command.getBookId(), "bookId");
        AggregateLifecycle.apply(new BorrowingRequestedEvent(
                command.getBorrowingId(),
                command.getEmployeeId(),
                command.getBookId()
        ));
    }

    @CommandHandler
    public void handle(CompleteBorrowingCommand command) {
        if (status != BorrowingStatus.PENDING && status != BorrowingStatus.BORROWED) {
            throw new IllegalStateException("Borrowing is not pending: " + id);
        }
        AggregateLifecycle.apply(new BorrowingApprovedEvent(id, employeeId, bookId));
    }

    @CommandHandler
    public boolean handle(CheckBorrowingPendingCommand command) {
        return status == BorrowingStatus.PENDING;
    }

    @CommandHandler
    public void handle(RejectBorrowingCommand command) {
        if (status != BorrowingStatus.PENDING && status != BorrowingStatus.REJECTED) {
            throw new IllegalStateException("Borrowing cannot be rejected from status " + status);
        }
        AggregateLifecycle.apply(new BorrowingRejectedEvent(
                id,
                employeeId,
                bookId,
                command.getReason()
        ));
    }

    @CommandHandler
    public void handle(RequestReturnCommand command) {
        if (status != BorrowingStatus.BORROWED && status != BorrowingStatus.RETURN_PENDING) {
            throw new IllegalStateException("Borrowing is not active: " + id);
        }
        AggregateLifecycle.apply(new BorrowingReturnRequestedEvent(id, employeeId, bookId));
    }

    @CommandHandler
    public void handle(CompleteReturnCommand command) {
        if (status != BorrowingStatus.RETURN_PENDING && status != BorrowingStatus.RETURNED) {
            throw new IllegalStateException("Borrowing is not awaiting return: " + id);
        }
        AggregateLifecycle.apply(new BorrowingReturnedEvent(id, employeeId, bookId));
    }

    @EventSourcingHandler
    public void on(BorrowingRequestedEvent event) {
        id = event.getBorrowingId();
        employeeId = event.getEmployeeId();
        bookId = event.getBookId();
        status = BorrowingStatus.PENDING;
    }

    @EventSourcingHandler
    public void on(BorrowingApprovedEvent event) {
        status = BorrowingStatus.BORROWED;
    }

    @EventSourcingHandler
    public void on(BorrowingRejectedEvent event) {
        status = BorrowingStatus.REJECTED;
    }

    @EventSourcingHandler
    public void on(BorrowingReturnRequestedEvent event) {
        status = BorrowingStatus.RETURN_PENDING;
    }

    @EventSourcingHandler
    public void on(BorrowingReturnedEvent event) {
        status = BorrowingStatus.RETURNED;
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}
