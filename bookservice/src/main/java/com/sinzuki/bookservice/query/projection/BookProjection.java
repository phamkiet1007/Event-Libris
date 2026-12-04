package com.sinzuki.bookservice.query.projection;

import com.sinzuki.bookservice.command.data.Book;
import com.sinzuki.bookservice.command.data.BookRepository;
import com.sinzuki.bookservice.command.event.BookCreatedEvent;
import com.sinzuki.bookservice.query.model.BookResponseModel;
import com.sinzuki.bookservice.query.queries.GetAllBookQuery;
import com.sinzuki.bookservice.query.queries.GetBookDetailQuery;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Component
public class BookProjection {

    private final BookRepository bookRepository;

    public BookProjection(BookRepository bookRepository) {
        this.bookRepository = bookRepository;
    }

    @QueryHandler
    public List<BookResponseModel> handle(GetAllBookQuery query) {
        List<Book> books = bookRepository.findAll();
        List<BookResponseModel> listBookResponse = new ArrayList<>();
        books.forEach(book -> {
            BookResponseModel model = new BookResponseModel();
            BeanUtils.copyProperties(book, model);
            listBookResponse.add(model);
        });

        return listBookResponse;
    }

    @QueryHandler
    public Optional<BookResponseModel> handle(GetBookDetailQuery query) {
        return bookRepository.findById(query.getId())
                .map(book -> {
                    BookResponseModel response = new BookResponseModel();
                    BeanUtils.copyProperties(book, response);
                    return response;
                });
    }
}
