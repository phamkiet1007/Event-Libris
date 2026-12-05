package com.sinzuki.commonservice.advice;

import com.sinzuki.commonservice.model.ErrorMessage;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExceptionAdviceTest {

    private final ExceptionAdvice advice = new ExceptionAdvice();

    @Test
    void preservesNotFoundStatusWrappedByAsyncQueryHandling() {
        ResponseStatusException notFound = new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Book not found"
        );

        ResponseEntity<ErrorMessage> response = advice.handleException(
                new CompletionException(notFound)
        );

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals("404", response.getBody().getCode());
        assertEquals("Book not found", response.getBody().getMessage());
    }

    @Test
    void mapsUnexpectedErrorsToInternalServerError() {
        ResponseEntity<ErrorMessage> response = advice.handleException(
                new IllegalStateException("unexpected")
        );

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals("9999", response.getBody().getCode());
    }
}
