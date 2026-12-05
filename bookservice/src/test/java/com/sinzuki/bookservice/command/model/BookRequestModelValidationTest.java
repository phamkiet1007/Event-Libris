package com.sinzuki.bookservice.command.model;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;

class BookRequestModelValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void rejectsBlankNameAndAuthor() {
        BookRequestModel model = new BookRequestModel(null, " ", " ", null);

        assertFalse(validator.validate(model).isEmpty());
    }

    @Test
    void rejectsAuthorLongerThanLimit() {
        BookRequestModel model = new BookRequestModel(null, "Valid title", "a".repeat(101), null);

        assertFalse(validator.validate(model).isEmpty());
    }
}
