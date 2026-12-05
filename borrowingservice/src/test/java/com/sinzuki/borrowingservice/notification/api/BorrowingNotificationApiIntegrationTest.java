package com.sinzuki.borrowingservice.notification.api;

import com.sinzuki.borrowingservice.notification.controller.BorrowingNotificationController;
import com.sinzuki.borrowingservice.notification.data.BorrowingNotification;
import com.sinzuki.borrowingservice.notification.data.BorrowingNotificationRepository;
import com.sinzuki.borrowingservice.notification.model.BorrowingNotificationType;
import com.sinzuki.borrowingservice.security.SecurityConfiguration;
import com.sinzuki.commonservice.advice.ExceptionAdvice;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = BorrowingNotificationController.class)
@Import({ExceptionAdvice.class, SecurityConfiguration.class})
class BorrowingNotificationApiIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BorrowingNotificationRepository repository;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void userReadsOnlyTheirNotifications() throws Exception {
        when(repository.findAllByEmployeeIdOrderByCreatedAtDesc("employee-1"))
                .thenReturn(List.of(notification("notification-1", "employee-1", false)));

        mockMvc.perform(get("/api/v1/notifications").with(jwtFor("USER", "employee-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("notification-1"))
                .andExpect(jsonPath("$[0].read").value(false));

        verify(repository).findAllByEmployeeIdOrderByCreatedAtDesc("employee-1");
    }

    @Test
    void userCannotMarkAnotherEmployeesNotificationRead() throws Exception {
        when(repository.findByIdAndEmployeeId("notification-1", "employee-1"))
                .thenReturn(Optional.empty());

        mockMvc.perform(patch("/api/v1/notifications/notification-1/read")
                        .with(jwtFor("USER", "employee-1")))
                .andExpect(status().isNotFound());

        verify(repository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void markingOwnedNotificationReadIsIdempotent() throws Exception {
        BorrowingNotification notification = notification("notification-1", "employee-1", false);
        when(repository.findByIdAndEmployeeId("notification-1", "employee-1"))
                .thenReturn(Optional.of(notification));

        for (int attempt = 0; attempt < 2; attempt++) {
            mockMvc.perform(patch("/api/v1/notifications/notification-1/read")
                            .with(jwtFor("USER", "employee-1")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.read").value(true));
        }

        verify(repository).save(notification);
    }

    @Test
    void unauthenticatedRequestIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/notifications"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void userWithoutEmployeeIdCannotReadInbox() throws Exception {
        mockMvc.perform(get("/api/v1/notifications").with(jwtFor("USER", null)))
                .andExpect(status().isForbidden());

        verify(repository, never()).findAllByEmployeeIdOrderByCreatedAtDesc(
                org.mockito.ArgumentMatchers.anyString()
        );
    }

    private BorrowingNotification notification(String id, String employeeId, boolean read) {
        return new BorrowingNotification(
                id,
                employeeId,
                "borrow-1",
                "book-1",
                BorrowingNotificationType.BORROWING_APPROVED,
                "Your request to borrow book book-1 was approved.",
                Instant.parse("2026-12-05T00:00:00Z"),
                read,
                read ? Instant.parse("2026-12-05T00:01:00Z") : null
        );
    }

    private RequestPostProcessor jwtFor(String role, String employeeId) {
        String token = "test-token-" + role + "-" + employeeId;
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
