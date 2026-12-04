package com.sinzuki.borrowingservice.saga;

import com.sinzuki.borrowingservice.command.CompleteReturnCommand;
import com.sinzuki.borrowingservice.command.event.BorrowingReturnRequestedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingReturnedEvent;
import com.sinzuki.commonservice.integration.ReleaseBookCommand;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.modelling.saga.EndSaga;
import org.axonframework.modelling.saga.SagaEventHandler;
import org.axonframework.modelling.saga.StartSaga;
import org.axonframework.spring.stereotype.Saga;
import org.springframework.beans.factory.annotation.Autowired;

@Saga
public class BorrowingReturnSaga {
    @Autowired
    private transient CommandGateway commandGateway;

    @StartSaga
    @SagaEventHandler(associationProperty = "borrowingId")
    public void on(BorrowingReturnRequestedEvent event) {
        commandGateway.sendAndWait(new ReleaseBookCommand(event.getBookId(), event.getBorrowingId()));
        commandGateway.sendAndWait(new CompleteReturnCommand(event.getBorrowingId()));
    }

    @EndSaga
    @SagaEventHandler(associationProperty = "borrowingId")
    public void on(BorrowingReturnedEvent event) {
    }
}
