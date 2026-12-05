package com.sinzuki.borrowingservice.query.data;

import com.sinzuki.borrowingservice.domain.BorrowingStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "borrowings")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class Borrowing {
    @Id
    private String id;

    private String employeeId;

    private String bookId;

    @Enumerated(EnumType.STRING)
    private BorrowingStatus status;

    private String reason;
}
