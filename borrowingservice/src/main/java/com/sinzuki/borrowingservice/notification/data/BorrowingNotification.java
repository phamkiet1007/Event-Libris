package com.sinzuki.borrowingservice.notification.data;

import com.sinzuki.borrowingservice.notification.model.BorrowingNotificationType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "borrowing_notifications")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class BorrowingNotification {
    @Id
    @Column(length = 128)
    private String id;

    @Column(nullable = false)
    private String employeeId;

    @Column(nullable = false)
    private String borrowingId;

    @Column(nullable = false)
    private String bookId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private BorrowingNotificationType type;

    @Column(nullable = false, length = 512)
    private String message;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    private Instant readAt;
}
