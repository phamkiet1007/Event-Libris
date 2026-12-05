package com.sinzuki.notificationworker;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

@Component
class NotificationRecipientClient {
    private final RestClient client;

    NotificationRecipientClient(RestClient.Builder builder,
            @Value("${notification.user-service-url}") String url,
            @Value("${notification.lookup-token}") String token) {
        Assert.hasText(token, "NOTIFICATION_LOOKUP_TOKEN is required");
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.client = builder.baseUrl(url).requestFactory(factory)
                .defaultHeader("X-Notification-Token", token).build();
    }

    Optional<String> find(BorrowingEmailEvent event) {
        try {
            var response = client.post().uri("/internal/notification-recipient")
                    .body(new Lookup(event.employeeId(), event.occurredAt()))
                    .retrieve().toEntity(Recipient.class);
            if (response.getStatusCode().value() == 204) {
                return Optional.empty();
            }
            Recipient recipient = response.getBody();
            if (response.getStatusCode().value() != 200 || recipient == null
                    || recipient.email() == null || recipient.email().isBlank()) {
                throw new RetryableDeliveryFailure("Invalid recipient lookup response");
            }
            return Optional.of(recipient.email());
        } catch (RestClientException exception) {
            throw new RetryableDeliveryFailure("Recipient lookup failed");
        }
    }

    private record Lookup(String employeeId, Instant occurredAt) {
    }

    private record Recipient(String email) {
    }
}
