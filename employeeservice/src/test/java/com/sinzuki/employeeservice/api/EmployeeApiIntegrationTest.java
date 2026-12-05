package com.sinzuki.employeeservice.api;

import com.sinzuki.commonservice.advice.ExceptionAdvice;
import com.sinzuki.employeeservice.security.SecurityConfiguration;
import com.sinzuki.employeeservice.command.command.CreateEmployeeCommand;
import com.sinzuki.employeeservice.command.command.UpdateEmployeeCommand;
import com.sinzuki.employeeservice.command.controller.EmployeeCommandController;
import com.sinzuki.employeeservice.command.data.EmployeeRepository;
import com.sinzuki.employeeservice.query.controller.EmployeeQueryController;
import com.sinzuki.employeeservice.query.queries.GetEmployeeDetailQuery;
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

import java.util.Optional;
import java.util.List;
import java.util.Map;
import java.time.Instant;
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

@WebMvcTest(controllers = {EmployeeCommandController.class, EmployeeQueryController.class})
@Import({ExceptionAdvice.class, SecurityConfiguration.class})
class EmployeeApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CommandGateway commandGateway;

    @MockitoBean
    private QueryGateway queryGateway;

    @MockitoBean
    private EmployeeRepository employeeRepository;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void createEndpointValidatesRequestAndDispatchesCommand() throws Exception {
        when(commandGateway.sendAndWait(any())).thenReturn("employee-1");

        mockMvc.perform(post("/api/v1/employees")
                        .with(adminJwt())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"firstName":"Kiet","lastName":"Pham","kin":"kin"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value("employee-1"));

        var command = org.mockito.ArgumentCaptor.forClass(CreateEmployeeCommand.class);
        verify(commandGateway).sendAndWait(command.capture());
        assertNotNull(command.getValue().getId());
        assertEquals("Kiet", command.getValue().getFirstName());
        assertEquals("Pham", command.getValue().getLastName());
        assertEquals("kin", command.getValue().getKin());
        assertEquals(false, command.getValue().getIsDisciplined());
    }

    @Test
    void updateEndpointDispatchesCommand() throws Exception {
        when(commandGateway.sendAndWait(any())).thenReturn("employee-1");

        mockMvc.perform(put("/api/v1/employees/employee-1")
                        .with(adminJwt())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"firstName":"Kiet","lastName":"Pham","kin":"kin","isDisciplined":true}
                                """))
                .andExpect(status().isOk());

        var command = org.mockito.ArgumentCaptor.forClass(UpdateEmployeeCommand.class);
        verify(commandGateway).sendAndWait(command.capture());
        assertEquals("employee-1", command.getValue().getId());
        assertEquals(true, command.getValue().getIsDisciplined());
    }

    @Test
    void invalidCreateRequestReturnsBadRequestWithoutDispatchingCommand() throws Exception {
        mockMvc.perform(post("/api/v1/employees")
                        .with(adminJwt())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"firstName":"","lastName":" ","kin":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.firstName").value("First name is required"))
                .andExpect(jsonPath("$.lastName").value("Last name is required"))
                .andExpect(jsonPath("$.Kin").value("Kin is required"));

        verifyNoInteractions(commandGateway);
    }

    @Test
    void missingEmployeeReturnsNotFound() throws Exception {
        doReturn(CompletableFuture.completedFuture(Optional.empty()))
                .when(queryGateway)
                .query(any(GetEmployeeDetailQuery.class), any(ResponseType.class));

        mockMvc.perform(get("/api/v1/employees/missing").with(adminJwt()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Employee not found: missing"));
    }

    @Test
    void userCannotReadEmployeeRecords() throws Exception {
        mockMvc.perform(get("/api/v1/employees")
                        .with(jwtFor("USER")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(queryGateway);
    }

    @Test
    void unauthenticatedRequestIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/employees"))
                .andExpect(status().isUnauthorized());
    }

    private RequestPostProcessor adminJwt() {
        return jwtFor("ADMIN");
    }

    private RequestPostProcessor jwtFor(String role) {
        String token = "test-token-" + role;
        Instant now = Instant.now();
        Jwt jwt = Jwt.withTokenValue(token)
                .header("alg", "RS256")
                .issuer("http://localhost:8081/realms/event-libris")
                .subject("test-user")
                .audience(List.of("event-libris-api"))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("realm_access", Map.of("roles", List.of(role)))
                .build();
        when(jwtDecoder.decode(token)).thenReturn(jwt);
        return request -> {
            request.addHeader("Authorization", "Bearer " + token);
            return request;
        };
    }
}
