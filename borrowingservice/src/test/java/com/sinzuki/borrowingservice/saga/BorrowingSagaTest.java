package com.sinzuki.borrowingservice.saga;

import com.sinzuki.borrowingservice.command.CompleteBorrowingCommand;
import com.sinzuki.borrowingservice.command.CompleteReturnCommand;
import com.sinzuki.borrowingservice.command.CheckBorrowingPendingCommand;
import com.sinzuki.borrowingservice.command.RejectBorrowingCommand;
import com.sinzuki.borrowingservice.command.event.BorrowingReturnRequestedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingRequestedEvent;
import com.sinzuki.commonservice.integration.EmployeeEligibilityResponse;
import com.sinzuki.commonservice.integration.GetEmployeeEligibilityQuery;
import com.sinzuki.commonservice.integration.ReleaseBookCommand;
import com.sinzuki.commonservice.integration.ReserveBookCommand;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BorrowingSagaTest {

    @Test
    void eligibleEmployeeReservesBookAndCompletesBorrowing() {
        CommandGateway commandGateway = mock(CommandGateway.class);
        QueryGateway queryGateway = mock(QueryGateway.class);
        when(queryGateway.query(any(GetEmployeeEligibilityQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(new EmployeeEligibilityResponse(true, true)));
        when(commandGateway.sendAndWait(any(CheckBorrowingPendingCommand.class))).thenReturn(true);
        BorrowingSaga saga = saga(commandGateway, queryGateway);

        saga.on(new BorrowingRequestedEvent("borrowing-1", "employee-1", "book-1"));

        var reservation = org.mockito.ArgumentCaptor.forClass(ReserveBookCommand.class);
        verify(commandGateway).sendAndWait(reservation.capture());
        assertEquals("book-1", reservation.getValue().getBookId());
        assertEquals("borrowing-1", reservation.getValue().getBorrowingId());

        var completion = org.mockito.ArgumentCaptor.forClass(CompleteBorrowingCommand.class);
        verify(commandGateway).sendAndWait(completion.capture());
        assertEquals("borrowing-1", completion.getValue().getBorrowingId());
        verify(commandGateway, never()).sendAndWait(any(RejectBorrowingCommand.class));
    }

    @Test
    void ineligibleEmployeeRejectsWithoutReservingBook() {
        CommandGateway commandGateway = mock(CommandGateway.class);
        QueryGateway queryGateway = mock(QueryGateway.class);
        when(queryGateway.query(any(GetEmployeeEligibilityQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(new EmployeeEligibilityResponse(true, false)));
        when(commandGateway.sendAndWait(any(CheckBorrowingPendingCommand.class))).thenReturn(true);
        BorrowingSaga saga = saga(commandGateway, queryGateway);

        saga.on(new BorrowingRequestedEvent("borrowing-2", "employee-2", "book-2"));

        var rejection = org.mockito.ArgumentCaptor.forClass(RejectBorrowingCommand.class);
        verify(commandGateway).sendAndWait(rejection.capture());
        assertEquals("borrowing-2", rejection.getValue().getBorrowingId());
        assertEquals("Employee is not eligible to borrow", rejection.getValue().getReason());
        verify(commandGateway, never()).sendAndWait(any(ReserveBookCommand.class));
    }

    @Test
    void missingEmployeeIsRejected() {
        CommandGateway commandGateway = mock(CommandGateway.class);
        QueryGateway queryGateway = mock(QueryGateway.class);
        when(queryGateway.query(any(GetEmployeeEligibilityQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(new EmployeeEligibilityResponse(false, false)));
        when(commandGateway.sendAndWait(any(CheckBorrowingPendingCommand.class))).thenReturn(true);
        BorrowingSaga saga = saga(commandGateway, queryGateway);

        saga.on(new BorrowingRequestedEvent("borrowing-missing", "missing", "book-1"));

        var rejection = org.mockito.ArgumentCaptor.forClass(RejectBorrowingCommand.class);
        verify(commandGateway).sendAndWait(rejection.capture());
        assertEquals("Employee not found", rejection.getValue().getReason());
        verify(commandGateway, never()).sendAndWait(any(ReserveBookCommand.class));
    }

    @Test
    void unavailableBookRejectsBorrowing() {
        CommandGateway commandGateway = mock(CommandGateway.class);
        QueryGateway queryGateway = mock(QueryGateway.class);
        when(queryGateway.query(any(GetEmployeeEligibilityQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(new EmployeeEligibilityResponse(true, true)));
        when(commandGateway.sendAndWait(any(CheckBorrowingPendingCommand.class))).thenReturn(true);
        doAnswer(invocation -> {
            Object command = invocation.getArgument(0);
            if (command instanceof CheckBorrowingPendingCommand) {
                return true;
            }
            if (command instanceof ReserveBookCommand) {
                throw new CommandExecutionException("Book unavailable", null, null);
            }
            return null;
        }).when(commandGateway).sendAndWait(any());
        BorrowingSaga saga = saga(commandGateway, queryGateway);

        saga.on(new BorrowingRequestedEvent("borrowing-unavailable", "employee-1", "book-1"));

        var rejection = org.mockito.ArgumentCaptor.forClass(RejectBorrowingCommand.class);
        verify(commandGateway).sendAndWait(rejection.capture());
        assertEquals("Book is not available for borrowing", rejection.getValue().getReason());
        verify(commandGateway, never()).sendAndWait(any(CompleteBorrowingCommand.class));
    }

    @Test
    void failedBorrowingCompletionReleasesBookAndRejects() {
        CommandGateway commandGateway = mock(CommandGateway.class);
        QueryGateway queryGateway = mock(QueryGateway.class);
        when(queryGateway.query(any(GetEmployeeEligibilityQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(new EmployeeEligibilityResponse(true, true)));
        when(commandGateway.sendAndWait(any(CheckBorrowingPendingCommand.class))).thenReturn(true);
        doAnswer(invocation -> {
            Object command = invocation.getArgument(0);
            if (command instanceof CheckBorrowingPendingCommand) {
                return true;
            }
            if (command instanceof CompleteBorrowingCommand) {
                throw new CommandExecutionException("Borrowing completion failed", null, null);
            }
            return null;
        }).when(commandGateway).sendAndWait(any());
        BorrowingSaga saga = saga(commandGateway, queryGateway);

        saga.on(new BorrowingRequestedEvent("borrowing-3", "employee-3", "book-3"));

        verify(commandGateway).sendAndWait(any(ReserveBookCommand.class));
        var release = org.mockito.ArgumentCaptor.forClass(ReleaseBookCommand.class);
        verify(commandGateway).sendAndWait(release.capture());
        assertEquals("book-3", release.getValue().getBookId());
        assertEquals("borrowing-3", release.getValue().getBorrowingId());
        var rejection = org.mockito.ArgumentCaptor.forClass(RejectBorrowingCommand.class);
        verify(commandGateway).sendAndWait(rejection.capture());
        assertEquals("Borrowing could not be completed", rejection.getValue().getReason());
    }

    @Test
    void returnSagaReleasesBookBeforeCompletingReturn() {
        CommandGateway commandGateway = mock(CommandGateway.class);
        BorrowingReturnSaga saga = new BorrowingReturnSaga();
        ReflectionTestUtils.setField(saga, "commandGateway", commandGateway);

        saga.on(new BorrowingReturnRequestedEvent("borrowing-4", "employee-4", "book-4"));

        var release = org.mockito.ArgumentCaptor.forClass(ReleaseBookCommand.class);
        verify(commandGateway).sendAndWait(release.capture());
        assertEquals("book-4", release.getValue().getBookId());
        assertEquals("borrowing-4", release.getValue().getBorrowingId());
        var completion = org.mockito.ArgumentCaptor.forClass(CompleteReturnCommand.class);
        verify(commandGateway).sendAndWait(completion.capture());
        assertEquals("borrowing-4", completion.getValue().getBorrowingId());
    }

    private BorrowingSaga saga(CommandGateway commandGateway, QueryGateway queryGateway) {
        BorrowingSaga saga = new BorrowingSaga();
        ReflectionTestUtils.setField(saga, "commandGateway", commandGateway);
        ReflectionTestUtils.setField(saga, "queryGateway", queryGateway);
        return saga;
    }
}
