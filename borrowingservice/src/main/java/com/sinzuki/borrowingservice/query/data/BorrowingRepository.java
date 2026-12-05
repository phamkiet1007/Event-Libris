package com.sinzuki.borrowingservice.query.data;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BorrowingRepository extends JpaRepository<Borrowing, String> {
    java.util.List<Borrowing> findAllByEmployeeId(String employeeId);
}
