package com.sinzuki.employeeservice.command.aggregate;

import com.sinzuki.employeeservice.command.command.CreateEmployeeCommand;
import com.sinzuki.employeeservice.command.command.DeleteEmployeeCommand;
import com.sinzuki.employeeservice.command.command.UpdateEmployeeCommand;
import com.sinzuki.employeeservice.command.event.EmployeeCreatedEvent;
import com.sinzuki.employeeservice.command.event.EmployeeDeletedEvent;
import com.sinzuki.employeeservice.command.event.EmployeeUpdatedEvent;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.axonframework.test.aggregate.FixtureConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EmployeeAggregateTest {

    private FixtureConfiguration<EmployeeAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(EmployeeAggregate.class);
    }

    @Test
    void createEmployeePublishesCreatedEvent() {
        fixture.givenNoPriorActivity()
                .when(new CreateEmployeeCommand("employee-1", "Kiet", "Pham", "kin", false))
                .expectEvents(new EmployeeCreatedEvent("employee-1", "Kiet", "Pham", "kin", false));
    }

    @Test
    void updateEmployeePublishesUpdatedEvent() {
        fixture.given(new EmployeeCreatedEvent("employee-1", "Kiet", "Pham", "kin", false))
                .when(new UpdateEmployeeCommand("employee-1", "New", "Name", "kin-2", true))
                .expectEvents(new EmployeeUpdatedEvent("employee-1", "New", "Name", "kin-2", true));
    }

    @Test
    void deleteEmployeePublishesDeletedEventAndMarksAggregateDeleted() {
        fixture.given(new EmployeeCreatedEvent("employee-1", "Kiet", "Pham", "kin", false))
                .when(new DeleteEmployeeCommand("employee-1"))
                .expectEvents(new EmployeeDeletedEvent("employee-1"))
                .expectMarkedDeleted();
    }

    @Test
    void createEmployeeRejectsMissingName() {
        fixture.givenNoPriorActivity()
                .when(new CreateEmployeeCommand("employee-1", " ", "Pham", "kin", false))
                .expectException(IllegalArgumentException.class);
    }
}
