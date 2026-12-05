package com.sinzuki.borrowingservice.command.event;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@AllArgsConstructor
@NoArgsConstructor
public class BorrowingReturnRequestedEvent {
    private String borrowingId;
    private String employeeId;
    private String bookId;
}
