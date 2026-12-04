package com.sinzuki.borrowingservice.command.event;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@AllArgsConstructor
@NoArgsConstructor
public class BorrowingRejectedEvent {
    private String borrowingId;
    private String employeeId;
    private String bookId;
    private String reason;
}
