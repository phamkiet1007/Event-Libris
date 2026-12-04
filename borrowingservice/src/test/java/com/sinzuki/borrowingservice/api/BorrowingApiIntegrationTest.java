package com.sinzuki.borrowingservice.api;

import com.sinzuki.borrowingservice.command.RequestReturnCommand;
import com.sinzuki.borrowingservice.command.StartBorrowingCommand;
import com.sinzuki.borrowingservice.command.controller.BorrowingCommandController;
import com.sinzuki.borrowingservice.command.model.BorrowingRequestModel;
import com.sinzuki.borrowingservice.query.controller.BorrowingQueryController;
import com.sinzuki.borrowingservice.query.GetBorrowingDetailQuery;
import com.sinzuki.commonservice.advice.ExceptionAdvice;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {BorrowingCommandController.class, BorrowingQueryController.class})
@Import(ExceptionAdvice.class)
class BorrowingApiIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CommandGateway commandGateway;

    @MockitoBean
    private QueryGateway queryGateway;

    @Test
    void borrowEndpointAcceptsRequestAndReturnsPendingId() throws Exception {
        when(commandGateway.sendAndWait(any())).thenReturn(null);

        mockMvc.perform(post("/api/v1/borrowings")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"employeeId":"employee-1","bookId":"book-1"}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PENDING"));

        var command = org.mockito.ArgumentCaptor.forClass(StartBorrowingCommand.class);
        verify(commandGateway).sendAndWait(command.capture());
        assertNotNull(command.getValue().getBorrowingId());
    }

    @Test
    void invalidBorrowingRequestDoesNotDispatchCommand() throws Exception {
        mockMvc.perform(post("/api/v1/borrowings")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"employeeId":"","bookId":"book-1"}
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(commandGateway);
    }

    @Test
    void returnEndpointRequestsReturn() throws Exception {
        when(commandGateway.sendAndWait(any())).thenReturn(null);

        mockMvc.perform(post("/api/v1/borrowings/borrowing-1/return"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("RETURN_PENDING"));

        var command = org.mockito.ArgumentCaptor.forClass(RequestReturnCommand.class);
        verify(commandGateway).sendAndWait(command.capture());
        org.junit.jupiter.api.Assertions.assertEquals("borrowing-1", command.getValue().getBorrowingId());
    }

    @Test
    void missingBorrowingReturnsNotFound() throws Exception {
        doReturn(CompletableFuture.completedFuture(Optional.empty()))
                .when(queryGateway)
                .query(any(GetBorrowingDetailQuery.class), any(ResponseType.class));

        mockMvc.perform(get("/api/v1/borrowings/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Borrowing not found: missing"));
    }
}
