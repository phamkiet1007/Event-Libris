package com.sinzuki.bookservice.command.event;

import com.sinzuki.bookservice.command.data.Book;
import com.sinzuki.bookservice.command.data.BookRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BookEventsHandlerTest {

    @Test
    void reservationAndReleaseUpdateReadModelAvailability() {
        BookRepository repository = mock(BookRepository.class);
        Book book = new Book("book-1", "Title", "Author", true);
        when(repository.findById("book-1")).thenReturn(Optional.of(book));
        BookEventsHandler handler = new BookEventsHandler(repository);

        handler.on(new BookReservedEvent("book-1", "borrowing-1"));
        assertEquals(false, book.getIsReady());

        handler.on(new BookReleasedEvent("book-1", "borrowing-1"));
        assertEquals(true, book.getIsReady());
    }
}
