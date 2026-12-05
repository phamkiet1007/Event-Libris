package com.sinzuki.borrowingservice.saga;

import com.sinzuki.borrowingservice.command.CompleteBorrowingCommand;
import com.sinzuki.borrowingservice.command.CheckBorrowingPendingCommand;
import com.sinzuki.borrowingservice.command.RejectBorrowingCommand;
import com.sinzuki.borrowingservice.command.event.BorrowingApprovedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingRejectedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingRequestedEvent;
import com.sinzuki.commonservice.integration.EmployeeEligibilityResponse;
import com.sinzuki.commonservice.integration.GetEmployeeEligibilityQuery;
import com.sinzuki.commonservice.integration.ReleaseBookCommand;
import com.sinzuki.commonservice.integration.ReserveBookCommand;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.axonframework.modelling.saga.EndSaga;
import org.axonframework.modelling.saga.SagaEventHandler;
import org.axonframework.modelling.saga.StartSaga;
import org.axonframework.modelling.saga.SagaLifecycle;
import org.axonframework.spring.stereotype.Saga;
import org.springframework.beans.factory.annotation.Autowired;

@Saga
public class BorrowingSaga {
    @Autowired
    private transient CommandGateway commandGateway;

    @Autowired
    private transient QueryGateway queryGateway;

    @StartSaga
    @SagaEventHandler(associationProperty = "borrowingId")
    public void on(BorrowingRequestedEvent event) {
        Boolean pending = commandGateway.sendAndWait(new CheckBorrowingPendingCommand(event.getBorrowingId()));
        if (!Boolean.TRUE.equals(pending)) {
            SagaLifecycle.end();
            return;
        }

        EmployeeEligibilityResponse eligibility = queryGateway.query(
                new GetEmployeeEligibilityQuery(event.getEmployeeId()),
                ResponseTypes.instanceOf(EmployeeEligibilityResponse.class)
        ).join();

        if (!eligibility.isFound()) {
            reject(event, "Employee not found");
            return;
        }
        if (!eligibility.isEligible()) {
            reject(event, "Employee is not eligible to borrow");
            return;
        }

        try {
            commandGateway.sendAndWait(new ReserveBookCommand(event.getBookId(), event.getBorrowingId()));
        } catch (CommandExecutionException exception) {
            reject(event, "Book is not available for borrowing");
            return;
        }

        try {
            commandGateway.sendAndWait(new CompleteBorrowingCommand(event.getBorrowingId()));
        } catch (CommandExecutionException exception) {
            commandGateway.sendAndWait(
                    new ReleaseBookCommand(event.getBookId(), event.getBorrowingId())
            );
            reject(event, "Borrowing could not be completed");
        }
    }

    @EndSaga
    @SagaEventHandler(associationProperty = "borrowingId")
    public void on(BorrowingApprovedEvent event) {
    }

    @EndSaga
    @SagaEventHandler(associationProperty = "borrowingId")
    public void on(BorrowingRejectedEvent event) {
    }

    private void reject(BorrowingRequestedEvent event, String reason) {
        commandGateway.sendAndWait(new RejectBorrowingCommand(event.getBorrowingId(), reason));
    }
}
