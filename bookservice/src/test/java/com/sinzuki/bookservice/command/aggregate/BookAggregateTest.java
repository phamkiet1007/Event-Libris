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
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.axonframework.test.aggregate.FixtureConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BookAggregateTest {

    private FixtureConfiguration<BookAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(BookAggregate.class);
    }

    @Test
    void createBookPublishesCreatedEvent() {
        fixture.givenNoPriorActivity()
                .when(new CreateBookCommand("book-1", "Clean Code", "Robert Martin", null))
                .expectEvents(new BookCreatedEvent("book-1", "Clean Code", "Robert Martin", true));
    }

    @Test
    void updateBookPreservesAvailabilityWhenCommandOmitsIt() {
        fixture.given(new BookCreatedEvent("book-1", "Old title", "Author", false))
                .when(new UpdateBookCommand("book-1", "New title", "Author", null))
                .expectEvents(new BookUpdatedEvent("book-1", "New title", "Author", false));
    }

    @Test
    void deleteBookPublishesDeletedEventAndMarksAggregateDeleted() {
        fixture.given(new BookCreatedEvent("book-1", "Title", "Author", true))
                .when(new DeleteBookCommand("book-1"))
                .expectEvents(new BookDeletedEvent("book-1"))
                .expectMarkedDeleted();
    }

    @Test
    void createBookRejectsBlankName() {
        fixture.givenNoPriorActivity()
                .when(new CreateBookCommand("book-1", " ", "Author", true))
                .expectException(IllegalArgumentException.class);
    }

    @Test
    void reserveBookMarksItUnavailableAndIsIdempotentForSameBorrowing() {
        fixture.given(new BookCreatedEvent("book-1", "Title", "Author", true))
                .when(new ReserveBookCommand("book-1", "borrowing-1"))
                .expectEvents(new BookReservedEvent("book-1", "borrowing-1"));

        fixture.given(
                        new BookCreatedEvent("book-1", "Title", "Author", true),
                        new BookReservedEvent("book-1", "borrowing-1")
                )
                .when(new ReserveBookCommand("book-1", "borrowing-1"))
                .expectNoEvents();
    }

    @Test
    void reserveBookRejectsUnavailableBook() {
        fixture.given(new BookCreatedEvent("book-1", "Title", "Author", false))
                .when(new ReserveBookCommand("book-1", "borrowing-1"))
                .expectException(IllegalStateException.class);
    }

    @Test
    void releaseBookMakesReservedBookAvailableAndIsIdempotent() {
        fixture.given(
                        new BookCreatedEvent("book-1", "Title", "Author", true),
                        new BookReservedEvent("book-1", "borrowing-1")
                )
                .when(new ReleaseBookCommand("book-1", "borrowing-1"))
                .expectEvents(new BookReleasedEvent("book-1", "borrowing-1"));

        fixture.given(
                        new BookCreatedEvent("book-1", "Title", "Author", true),
                        new BookReservedEvent("book-1", "borrowing-1"),
                        new BookReleasedEvent("book-1", "borrowing-1")
                )
                .when(new ReleaseBookCommand("book-1", "borrowing-1"))
                .expectNoEvents();
    }

    @Test
    void borrowedBookCannotBeMarkedReadyOrDeleted() {
        fixture.given(
                        new BookCreatedEvent("book-1", "Title", "Author", true),
                        new BookReservedEvent("book-1", "borrowing-1")
                )
                .when(new UpdateBookCommand("book-1", "Title", "Author", true))
                .expectException(IllegalStateException.class);

        fixture.given(
                        new BookCreatedEvent("book-1", "Title", "Author", true),
                        new BookReservedEvent("book-1", "borrowing-1")
                )
                .when(new DeleteBookCommand("book-1"))
                .expectException(IllegalStateException.class);
    }

    @Test
    void cannotReplayOldReservationAfterBookWasReleased() {
        fixture.given(
                        new BookCreatedEvent("book-1", "Title", "Author", true),
                        new BookReservedEvent("book-1", "borrowing-1"),
                        new BookReleasedEvent("book-1", "borrowing-1")
                )
                .when(new ReserveBookCommand("book-1", "borrowing-1"))
                .expectException(IllegalStateException.class);
    }
}
