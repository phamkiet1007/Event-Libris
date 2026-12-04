package com.sinzuki.bookservice.command.event;

import com.sinzuki.bookservice.command.data.Book;
import com.sinzuki.bookservice.command.data.BookRepository;
import jakarta.persistence.EntityNotFoundException;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;

@Component
public class BookEventsHandler {

    private final BookRepository bookRepository;

    public BookEventsHandler(BookRepository bookRepository) {
        this.bookRepository = bookRepository;
    }

    @EventHandler
    public void on(BookCreatedEvent event) {
        Book book = new Book();
        BeanUtils.copyProperties(event, book);
        bookRepository.save(book);
    }

    @EventHandler
    public void on(BookUpdatedEvent event){
        Book book = bookRepository.findById(event.getId())
                .orElseThrow(() -> new EntityNotFoundException("Book not found: " + event.getId()));
        book.setName(event.getName());
        book.setAuthor(event.getAuthor());
        book.setIsReady(event.getIsReady());
        bookRepository.save(book);
    }

    @EventHandler
    public void on(BookReservedEvent event) {
        Book book = bookRepository.findById(event.getId())
                .orElseThrow(() -> new EntityNotFoundException("Book not found: " + event.getId()));
        book.setIsReady(false);
        bookRepository.save(book);
    }

    @EventHandler
    public void on(BookReleasedEvent event) {
        Book book = bookRepository.findById(event.getId())
                .orElseThrow(() -> new EntityNotFoundException("Book not found: " + event.getId()));
        book.setIsReady(true);
        bookRepository.save(book);
    }

    @EventHandler
    public void on(BookDeletedEvent event){
        Book book = bookRepository.findById(event.getId())
                .orElseThrow(() -> new EntityNotFoundException("Book not found: " + event.getId()));
        bookRepository.delete(book);
    }

}
