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
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.axonframework.test.aggregate.FixtureConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BorrowingAggregateTest {
    private FixtureConfiguration<BorrowingAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(BorrowingAggregate.class);
    }

    @Test
    void startBorrowingPublishesRequest() {
        fixture.givenNoPriorActivity()
                .when(new StartBorrowingCommand("borrowing-1", "employee-1", "book-1"))
                .expectEvents(new BorrowingRequestedEvent("borrowing-1", "employee-1", "book-1"));
    }

    @Test
    void completeBorrowingPublishesApproval() {
        fixture.given(new BorrowingRequestedEvent("borrowing-1", "employee-1", "book-1"))
                .when(new CompleteBorrowingCommand("borrowing-1"))
                .expectEvents(new BorrowingApprovedEvent("borrowing-1", "employee-1", "book-1"));
    }

    @Test
    void rejectBorrowingRecordsReason() {
        fixture.given(new BorrowingRequestedEvent("borrowing-1", "employee-1", "book-1"))
                .when(new RejectBorrowingCommand("borrowing-1", "Employee is not eligible to borrow"))
                .expectEvents(new BorrowingRejectedEvent(
                        "borrowing-1",
                        "employee-1",
                        "book-1",
                        "Employee is not eligible to borrow"
                ));
    }

    @Test
    void returnedBorrowingPublishesReturnEvents() {
        fixture.given(
                        new BorrowingRequestedEvent("borrowing-1", "employee-1", "book-1"),
                        new BorrowingApprovedEvent("borrowing-1", "employee-1", "book-1")
                )
                .when(new RequestReturnCommand("borrowing-1"))
                .expectEvents(new BorrowingReturnRequestedEvent("borrowing-1", "employee-1", "book-1"));

        fixture.given(
                        new BorrowingRequestedEvent("borrowing-1", "employee-1", "book-1"),
                        new BorrowingApprovedEvent("borrowing-1", "employee-1", "book-1"),
                        new BorrowingReturnRequestedEvent("borrowing-1", "employee-1", "book-1")
                )
                .when(new CompleteReturnCommand("borrowing-1"))
                .expectEvents(new BorrowingReturnedEvent("borrowing-1", "employee-1", "book-1"));
    }

    @Test
    void cannotCompleteReturnBeforeBorrowingIsApproved() {
        fixture.given(new BorrowingRequestedEvent("borrowing-1", "employee-1", "book-1"))
                .when(new CompleteReturnCommand("borrowing-1"))
                .expectException(IllegalStateException.class);
    }

    @Test
    void completionCommandsAreSafeToReplay() {
        fixture.given(
                        new BorrowingRequestedEvent("borrowing-1", "employee-1", "book-1"),
                        new BorrowingApprovedEvent("borrowing-1", "employee-1", "book-1")
                )
                .when(new CompleteBorrowingCommand("borrowing-1"))
                .expectEvents(new BorrowingApprovedEvent("borrowing-1", "employee-1", "book-1"));

        fixture.given(
                        new BorrowingRequestedEvent("borrowing-1", "employee-1", "book-1"),
                        new BorrowingApprovedEvent("borrowing-1", "employee-1", "book-1"),
                        new BorrowingReturnRequestedEvent("borrowing-1", "employee-1", "book-1"),
                        new BorrowingReturnedEvent("borrowing-1", "employee-1", "book-1")
                )
                .when(new CompleteReturnCommand("borrowing-1"))
                .expectEvents(new BorrowingReturnedEvent("borrowing-1", "employee-1", "book-1"));
    }

    @Test
    void pendingCheckPreventsReplayedSagaFromChangingCompletedBorrowing() {
        fixture.given(
                        new BorrowingRequestedEvent("borrowing-1", "employee-1", "book-1"),
                        new BorrowingApprovedEvent("borrowing-1", "employee-1", "book-1")
                )
                .when(new CheckBorrowingPendingCommand("borrowing-1"))
                .expectResultMessagePayload(false)
                .expectNoEvents();
    }
}
