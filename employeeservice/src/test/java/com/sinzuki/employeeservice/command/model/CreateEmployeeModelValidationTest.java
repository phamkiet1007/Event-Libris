package com.sinzuki.employeeservice.command.model;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;

class CreateEmployeeModelValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void rejectsBlankRequiredFields() {
        CreateEmployeeModel model = new CreateEmployeeModel(" ", "Pham", "kin");

        assertFalse(validator.validate(model).isEmpty());
    }

    @Test
    void rejectsFieldsLongerThanLimit() {
        CreateEmployeeModel model = new CreateEmployeeModel("Kiet", "Pham", "k".repeat(101));

        assertFalse(validator.validate(model).isEmpty());
    }
}
