package com.sinzuki.borrowingservice.notification.data;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BorrowingNotificationRepository extends JpaRepository<BorrowingNotification, String> {
    List<BorrowingNotification> findAllByEmployeeIdOrderByCreatedAtDesc(String employeeId);

    Optional<BorrowingNotification> findByIdAndEmployeeId(String id, String employeeId);
}
