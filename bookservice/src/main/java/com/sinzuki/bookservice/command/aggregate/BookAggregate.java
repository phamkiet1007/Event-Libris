package com.sinzuki.bookservice.command.aggregate;

import com.sinzuki.bookservice.command.command.CreateBookCommand;
import com.sinzuki.bookservice.command.command.DeleteBookCommand;
import com.sinzuki.bookservice.command.command.UpdateBookCommand;
import com.sinzuki.bookservice.command.event.BookCreatedEvent;
import com.sinzuki.bookservice.command.event.BookDeletedEvent;
import com.sinzuki.bookservice.command.event.BookUpdatedEvent;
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
        AggregateLifecycle.apply(new BookUpdatedEvent(
                command.getId(),
                command.getName(),
                command.getAuthor(),
                command.getIsReady() == null ? isReady : command.getIsReady()
        ));
    }

    @CommandHandler
    public void handle(DeleteBookCommand command) {
        AggregateLifecycle.apply(new BookDeletedEvent(command.getId()));
    }

    @EventSourcingHandler
    public void on(BookCreatedEvent event) {
        this.id = event.getId();
        this.name = event.getName();
        this.author = event.getAuthor();
        this.isReady = event.getIsReady();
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

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}
