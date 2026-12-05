package com.sinzuki.borrowingservice.api;

import com.sinzuki.borrowingservice.command.RequestReturnCommand;
import com.sinzuki.borrowingservice.command.StartBorrowingCommand;
import com.sinzuki.borrowingservice.command.controller.BorrowingCommandController;
import com.sinzuki.borrowingservice.query.GetAllBorrowingsQuery;
import com.sinzuki.borrowingservice.query.GetBorrowingDetailQuery;
import com.sinzuki.borrowingservice.query.controller.BorrowingQueryController;
import com.sinzuki.borrowingservice.query.model.BorrowingResponseModel;
import com.sinzuki.borrowingservice.security.SecurityConfiguration;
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
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.time.Instant;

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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {BorrowingCommandController.class, BorrowingQueryController.class})
@Import({ExceptionAdvice.class, SecurityConfiguration.class})
class BorrowingApiIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CommandGateway commandGateway;

    @MockitoBean
    private QueryGateway queryGateway;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void userBorrowUsesEmployeeIdFromToken() throws Exception {
        when(commandGateway.sendAndWait(any())).thenReturn(null);

        mockMvc.perform(post("/api/v1/borrowings")
                        .with(userJwt("employee-1"))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"bookId":"book-1"}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PENDING"));

        var command = org.mockito.ArgumentCaptor.forClass(StartBorrowingCommand.class);
        verify(commandGateway).sendAndWait(command.capture());
        assertNotNull(command.getValue().getBorrowingId());
        assertEquals("employee-1", command.getValue().getEmployeeId());
    }

    @Test
    void userCannotBorrowOnBehalfOfAnotherEmployee() throws Exception {
        mockMvc.perform(post("/api/v1/borrowings")
                        .with(userJwt("employee-1"))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"employeeId":"employee-2","bookId":"book-1"}
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(commandGateway);
    }

    @Test
    void userWithoutEmployeeIdClaimCannotBorrow() throws Exception {
        mockMvc.perform(post("/api/v1/borrowings")
                        .with(jwtToken("USER", null))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"bookId":"book-1"}
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(commandGateway);
    }

    @Test
    void adminCanBorrowOnBehalfOfAnEmployee() throws Exception {
        when(commandGateway.sendAndWait(any())).thenReturn(null);

        mockMvc.perform(post("/api/v1/borrowings")
                        .with(adminJwt())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"employeeId":"employee-2","bookId":"book-1"}
                                """))
                .andExpect(status().isAccepted());

        var command = org.mockito.ArgumentCaptor.forClass(StartBorrowingCommand.class);
        verify(commandGateway).sendAndWait(command.capture());
        assertEquals("employee-2", command.getValue().getEmployeeId());
    }

    @Test
    void invalidBorrowingRequestDoesNotDispatchCommand() throws Exception {
        mockMvc.perform(post("/api/v1/borrowings")
                        .with(userJwt("employee-1"))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"bookId":""}
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(commandGateway);
    }

    @Test
    void returnEndpointAllowsOwner() throws Exception {
        stubBorrowing("borrowing-1", "employee-1");

        mockMvc.perform(post("/api/v1/borrowings/borrowing-1/return")
                        .with(userJwt("employee-1")))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("RETURN_PENDING"));

        var command = org.mockito.ArgumentCaptor.forClass(RequestReturnCommand.class);
        verify(commandGateway).sendAndWait(command.capture());
        assertEquals("borrowing-1", command.getValue().getBorrowingId());
    }

    @Test
    void returnEndpointHidesBorrowingOwnedByAnotherEmployee() throws Exception {
        stubBorrowing("borrowing-1", "employee-2");

        mockMvc.perform(post("/api/v1/borrowings/borrowing-1/return")
                        .with(userJwt("employee-1")))
                .andExpect(status().isNotFound());

        verifyNoInteractions(commandGateway);
    }

    @Test
    void userCannotReadAnotherEmployeesBorrowing() throws Exception {
        stubBorrowing("borrowing-1", "employee-2");

        mockMvc.perform(get("/api/v1/borrowings/borrowing-1")
                        .with(userJwt("employee-1")))
                .andExpect(status().isNotFound());
    }

    @Test
    void userCanReadTheirOwnBorrowing() throws Exception {
        stubBorrowing("borrowing-1", "employee-1");

        mockMvc.perform(get("/api/v1/borrowings/borrowing-1")
                        .with(userJwt("employee-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employeeId").value("employee-1"));
    }

    @Test
    void userBorrowingListIsFilteredToTheirEmployeeId() throws Exception {
        doReturn(CompletableFuture.completedFuture(List.of()))
                .when(queryGateway)
                .query(any(GetAllBorrowingsQuery.class), any(ResponseType.class));

        mockMvc.perform(get("/api/v1/borrowings")
                        .with(userJwt("employee-1")))
                .andExpect(status().isOk());

        var query = org.mockito.ArgumentCaptor.forClass(GetAllBorrowingsQuery.class);
        verify(queryGateway).query(query.capture(), any(ResponseType.class));
        assertEquals("employee-1", query.getValue().getEmployeeId());
    }

    @Test
    void adminBorrowingListIsNotFiltered() throws Exception {
        doReturn(CompletableFuture.completedFuture(List.of()))
                .when(queryGateway)
                .query(any(GetAllBorrowingsQuery.class), any(ResponseType.class));

        mockMvc.perform(get("/api/v1/borrowings")
                        .with(adminJwt()))
                .andExpect(status().isOk());

        var query = org.mockito.ArgumentCaptor.forClass(GetAllBorrowingsQuery.class);
        verify(queryGateway).query(query.capture(), any(ResponseType.class));
        assertEquals(null, query.getValue().getEmployeeId());
    }

    @Test
    void unauthenticatedRequestIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/borrowings"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void missingBorrowingReturnsNotFound() throws Exception {
        doReturn(CompletableFuture.completedFuture(Optional.empty()))
                .when(queryGateway)
                .query(any(GetBorrowingDetailQuery.class), any(ResponseType.class));

        mockMvc.perform(get("/api/v1/borrowings/missing")
                        .with(userJwt("employee-1")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Borrowing not found: missing"));
    }

    private void stubBorrowing(String borrowingId, String employeeId) {
        doReturn(CompletableFuture.completedFuture(Optional.of(new BorrowingResponseModel(
                borrowingId,
                employeeId,
                "book-1",
                null,
                null
        ))))
                .when(queryGateway)
                .query(any(GetBorrowingDetailQuery.class), any(ResponseType.class));
    }

    private RequestPostProcessor userJwt(String employeeId) {
        return jwtToken("USER", employeeId);
    }

    private RequestPostProcessor adminJwt() {
        return jwtToken("ADMIN", null);
    }

    private RequestPostProcessor jwtToken(String role, String employeeId) {
        String token = "test-token-" + role;
        Instant now = Instant.now();
        Jwt.Builder builder = Jwt.withTokenValue(token)
                .header("alg", "RS256")
                .issuer("http://localhost:8081/realms/event-libris")
                .subject("test-user")
                .audience(List.of("event-libris-api"))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("realm_access", Map.of("roles", List.of(role)));
        if (employeeId != null) {
            builder.claim("employeeId", employeeId);
        }
        when(jwtDecoder.decode(token)).thenReturn(builder.build());
        return request -> {
            request.addHeader("Authorization", "Bearer " + token);
            return request;
        };
    }
}
