package com.sinzuki.userservice.profile;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;

@RestController
public class NotificationRecipientController {
    public static final String PATH = "/internal/notification-recipient";

    private final UserProfileRepository repository;
    private final byte[] expectedToken;

    public NotificationRecipientController(UserProfileRepository repository,
            @Value("${notification.lookup-token:}") String token) {
        this.repository = repository;
        this.expectedToken = token.getBytes(StandardCharsets.UTF_8);
    }

    @PostMapping(PATH)
    ResponseEntity<Recipient> lookup(
            @RequestHeader(name = "X-Notification-Token", defaultValue = "") String suppliedToken,
            @Valid @RequestBody Lookup request
    ) {
        if (expectedToken.length == 0 || !MessageDigest.isEqual(
                expectedToken, suppliedToken.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        var profiles = repository.findTop2ByEmployeeIdAndEmailNotificationsEnabledAtLessThanEqual(
                request.employeeId(), request.occurredAt());
        if (profiles.size() != 1) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(new Recipient(profiles.getFirst().getEmail()));
    }

    record Lookup(@NotBlank @Size(max = 100) String employeeId, @NotNull Instant occurredAt) {
    }

    record Recipient(String email) {
    }
}
