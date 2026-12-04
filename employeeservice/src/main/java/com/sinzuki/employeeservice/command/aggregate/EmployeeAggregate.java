package com.sinzuki.employeeservice.command.aggregate;

import com.sinzuki.employeeservice.command.command.CreateEmployeeCommand;
import com.sinzuki.employeeservice.command.command.DeleteEmployeeCommand;
import com.sinzuki.employeeservice.command.command.UpdateEmployeeCommand;
import com.sinzuki.employeeservice.command.event.EmployeeCreatedEvent;
import com.sinzuki.employeeservice.command.event.EmployeeDeletedEvent;
import com.sinzuki.employeeservice.command.event.EmployeeUpdatedEvent;
import lombok.NoArgsConstructor;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

@NoArgsConstructor
@Aggregate
public class EmployeeAggregate {
    @AggregateIdentifier
    private String id;
    private String firstName;
    private String lastName;
    private String Kin;
    private Boolean isDisciplined;

    @CommandHandler
    public EmployeeAggregate(CreateEmployeeCommand command) {
        requireText(command.getFirstName(), "firstName");
        requireText(command.getLastName(), "lastName");
        requireText(command.getKin(), "kin");
        AggregateLifecycle.apply(new EmployeeCreatedEvent(
                command.getId(),
                command.getFirstName(),
                command.getLastName(),
                command.getKin(),
                command.getIsDisciplined() != null && command.getIsDisciplined()
        ));
    }

    @CommandHandler
    public void handle(UpdateEmployeeCommand command) {
        requireText(command.getFirstName(), "firstName");
        requireText(command.getLastName(), "lastName");
        requireText(command.getKin(), "kin");
        AggregateLifecycle.apply(new EmployeeUpdatedEvent(
                command.getId(),
                command.getFirstName(),
                command.getLastName(),
                command.getKin(),
                command.getIsDisciplined()
        ));
    }

    @CommandHandler
    public void handle(DeleteEmployeeCommand command) {
        AggregateLifecycle.apply(new EmployeeDeletedEvent(command.getId()));
    }

    @EventSourcingHandler //lắng nghe và cập nhật trạng thái event
    public void on(EmployeeCreatedEvent event) {
        this.id = event.getId();
        this.firstName = event.getFirstName();
        this.lastName = event.getLastName();
        this.Kin = event.getKin();
        this.isDisciplined = event.getIsDisciplined();
    }

    @EventSourcingHandler //lắng nghe và cập nhật trạng thái event
    public void on(EmployeeUpdatedEvent event) {
        this.id = event.getId();
        this.firstName = event.getFirstName();
        this.lastName = event.getLastName();
        this.Kin = event.getKin();
        this.isDisciplined = event.getIsDisciplined();
    }

    @EventSourcingHandler
    public void on(EmployeeDeletedEvent event) {
        AggregateLifecycle.markDeleted();
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}
