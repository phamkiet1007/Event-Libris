package com.sinzuki.bookservice.api;

import com.sinzuki.bookservice.command.command.CreateBookCommand;
import com.sinzuki.bookservice.command.command.UpdateBookCommand;
import com.sinzuki.bookservice.command.controller.BookCommandController;
import com.sinzuki.bookservice.command.data.BookRepository;
import com.sinzuki.bookservice.query.controller.BookQueryController;
import com.sinzuki.bookservice.query.queries.GetBookDetailQuery;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {BookCommandController.class, BookQueryController.class})
@Import(ExceptionAdvice.class)
class BookApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CommandGateway commandGateway;

    @MockitoBean
    private QueryGateway queryGateway;

    @MockitoBean
    private BookRepository bookRepository;

    @Test
    void createEndpointValidatesRequestAndDispatchesCommand() throws Exception {
        when(commandGateway.sendAndWait(any())).thenReturn("book-1");

        mockMvc.perform(post("/api/v1/books")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"name":"Clean Code","author":"Robert Martin"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value("book-1"));

        var command = org.mockito.ArgumentCaptor.forClass(CreateBookCommand.class);
        verify(commandGateway).sendAndWait(command.capture());
        assertNotNull(command.getValue().getId());
        assertEquals("Clean Code", command.getValue().getName());
        assertEquals("Robert Martin", command.getValue().getAuthor());
        assertEquals(true, command.getValue().getIsReady());
    }

    @Test
    void updateEndpointDispatchesCommandWithOptionalAvailability() throws Exception {
        when(commandGateway.sendAndWait(any())).thenReturn("book-1");

        mockMvc.perform(put("/api/v1/books/book-1")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"name":"Clean Code, 2nd edition","author":"Robert Martin"}
                                """))
                .andExpect(status().isOk());

        var command = org.mockito.ArgumentCaptor.forClass(UpdateBookCommand.class);
        verify(commandGateway).sendAndWait(command.capture());
        assertEquals("book-1", command.getValue().getId());
        assertEquals(null, command.getValue().getIsReady());
    }

    @Test
    void invalidCreateRequestReturnsBadRequestWithoutDispatchingCommand() throws Exception {
        mockMvc.perform(post("/api/v1/books")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"name":"Valid title","author":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.author").value("Author is required"));

        verifyNoInteractions(commandGateway);
    }

    @Test
    void missingBookReturnsNotFound() throws Exception {
        doReturn(CompletableFuture.completedFuture(Optional.empty()))
                .when(queryGateway)
                .query(any(GetBookDetailQuery.class), any(ResponseType.class));

        mockMvc.perform(get("/api/v1/books/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Book not found: missing"));
    }
}
