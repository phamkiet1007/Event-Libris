package com.sinzuki.borrowingservice.query.model;

import com.sinzuki.borrowingservice.domain.BorrowingStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class BorrowingResponseModel {
    private String id;
    private String employeeId;
    private String bookId;
    private BorrowingStatus status;
    private String reason;
}
