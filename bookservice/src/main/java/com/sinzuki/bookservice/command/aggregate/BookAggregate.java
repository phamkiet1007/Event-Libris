package com.sinzuki.bookservice.command.aggregate;

import com.sinzuki.bookservice.command.command.CreateBookCommand;
import com.sinzuki.bookservice.command.command.DeleteBookCommand;
import com.sinzuki.bookservice.command.command.UpdateBookCommand;
import com.sinzuki.bookservice.command.event.BookCreatedEvent;
import com.sinzuki.bookservice.command.event.BookDeletedEvent;
import com.sinzuki.bookservice.command.event.BookReleasedEvent;
import com.sinzuki.bookservice.command.event.BookReservedEvent;
import com.sinzuki.bookservice.command.event.BookUpdatedEvent;
import com.sinzuki.commonservice.integration.ReleaseBookCommand;
import com.sinzuki.commonservice.integration.ReserveBookCommand;
import lombok.NoArgsConstructor;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

@Aggregate
@NoArgsConstructor
public class BookAggregate {
    @AggregateIdentifier
    private String id;

    private String name;

    private String author;

    private Boolean isReady;

    private String borrowingId;

    private String lastReleasedBorrowingId;

    @CommandHandler
    public BookAggregate(CreateBookCommand command) {
        requireText(command.getName(), "name");
        requireText(command.getAuthor(), "author");
        AggregateLifecycle.apply(new BookCreatedEvent(
                command.getId(),
                command.getName(),
                command.getAuthor(),
                command.getIsReady() == null || command.getIsReady()
        ));
    }

    @CommandHandler
    public void handle(UpdateBookCommand command) {
        requireText(command.getName(), "name");
        requireText(command.getAuthor(), "author");
        Boolean requestedReady = command.getIsReady() == null ? isReady : command.getIsReady();
        if (borrowingId != null && Boolean.TRUE.equals(requestedReady)) {
            throw new IllegalStateException("A borrowed book cannot be marked ready");
        }
        AggregateLifecycle.apply(new BookUpdatedEvent(
                command.getId(),
                command.getName(),
                command.getAuthor(),
                requestedReady
        ));
    }

    @CommandHandler
    public void handle(DeleteBookCommand command) {
        if (borrowingId != null) {
            throw new IllegalStateException("A borrowed book cannot be deleted");
        }
        AggregateLifecycle.apply(new BookDeletedEvent(command.getId()));
    }

    @CommandHandler
    public void handle(ReserveBookCommand command) {
        requireText(command.getBookId(), "bookId");
        requireText(command.getBorrowingId(), "borrowingId");
        if (command.getBorrowingId().equals(borrowingId)) {
            return;
        }
        if (command.getBorrowingId().equals(lastReleasedBorrowingId)) {
            throw new IllegalStateException("Borrowing has already returned this book: " + command.getBorrowingId());
        }
        if (borrowingId != null || !Boolean.TRUE.equals(isReady)) {
            throw new IllegalStateException("Book is not available for borrowing: " + id);
        }
        AggregateLifecycle.apply(new BookReservedEvent(id, command.getBorrowingId()));
    }

    @CommandHandler
    public void handle(ReleaseBookCommand command) {
        requireText(command.getBookId(), "bookId");
        requireText(command.getBorrowingId(), "borrowingId");
        if (borrowingId == null && command.getBorrowingId().equals(lastReleasedBorrowingId)) {
            return;
        }
        if (!command.getBorrowingId().equals(borrowingId)) {
            throw new IllegalStateException("Book is not reserved by borrowing: " + command.getBorrowingId());
        }
        AggregateLifecycle.apply(new BookReleasedEvent(id, command.getBorrowingId()));
    }

    @EventSourcingHandler
    public void on(BookCreatedEvent event) {
        this.id = event.getId();
        this.name = event.getName();
        this.author = event.getAuthor();
        this.isReady = event.getIsReady();
        this.borrowingId = null;
        this.lastReleasedBorrowingId = null;
    }

    @EventSourcingHandler
    public void on(BookUpdatedEvent event) {
        this.name = event.getName();
        this.author = event.getAuthor();
        this.isReady = event.getIsReady();
    }

    @EventSourcingHandler
    public void on(BookDeletedEvent event) {
        AggregateLifecycle.markDeleted();
    }

    @EventSourcingHandler
    public void on(BookReservedEvent event) {
        this.isReady = false;
        this.borrowingId = event.getBorrowingId();
        this.lastReleasedBorrowingId = null;
    }

    @EventSourcingHandler
    public void on(BookReleasedEvent event) {
        this.isReady = true;
        this.borrowingId = null;
        this.lastReleasedBorrowingId = event.getBorrowingId();
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}
