package com.sinzuki.commonservice.advice;

import com.sinzuki.commonservice.model.ErrorMessage;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Map;

@ControllerAdvice
public class ExceptionAdvice {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidationExceptions(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getAllErrors().forEach(error -> {
            String fieldName = ((org.springframework.validation.FieldError) error).getField();
            String errorMessage = error.getDefaultMessage();
            errors.put(fieldName, errorMessage);
        });
        return new ResponseEntity<>(errors, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorMessage> handleException(Exception e) {
        ResponseStatusException responseStatusException = findResponseStatusException(e);
        HttpStatus status = responseStatusException == null
                ? HttpStatus.INTERNAL_SERVER_ERROR
                : HttpStatus.valueOf(responseStatusException.getStatusCode().value());
        String message = responseStatusException == null
                ? e.getMessage()
                : responseStatusException.getReason();
        ErrorMessage errorMessage = new ErrorMessage(
                responseStatusException == null ? "9999" : Integer.toString(status.value()),
                message,
                status
        );
        return new ResponseEntity<>(errorMessage, status);
    }

    private ResponseStatusException findResponseStatusException(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof ResponseStatusException responseStatusException) {
                return responseStatusException;
            }
            current = current.getCause();
        }
        return null;
    }

}
