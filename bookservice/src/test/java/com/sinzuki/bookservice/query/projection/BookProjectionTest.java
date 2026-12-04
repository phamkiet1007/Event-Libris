package com.sinzuki.bookservice.query.projection;

import com.sinzuki.bookservice.command.data.Book;
import com.sinzuki.bookservice.command.data.BookRepository;
import com.sinzuki.bookservice.query.model.BookResponseModel;
import com.sinzuki.bookservice.query.queries.GetBookDetailQuery;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BookProjectionTest {

    @Test
    void detailQueryMapsBookToResponse() {
        BookRepository repository = mock(BookRepository.class);
        when(repository.findById("book-1"))
                .thenReturn(Optional.of(new Book("book-1", "Title", "Author", true)));
        BookProjection projection = new BookProjection(repository);

        BookResponseModel response = projection.handle(new GetBookDetailQuery("book-1")).orElseThrow();

        assertEquals("book-1", response.getId());
        assertEquals("Title", response.getName());
        assertEquals("Author", response.getAuthor());
        assertEquals(true, response.getIsReady());
    }

    @Test
    void missingBookReturnsEmptyResult() {
        BookRepository repository = mock(BookRepository.class);
        when(repository.findById("missing")).thenReturn(Optional.empty());
        BookProjection projection = new BookProjection(repository);

        assertEquals(Optional.empty(), projection.handle(new GetBookDetailQuery("missing")));
    }
}
