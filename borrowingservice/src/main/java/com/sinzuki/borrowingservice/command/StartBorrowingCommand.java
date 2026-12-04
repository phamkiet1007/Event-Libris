package com.sinzuki.borrowingservice.command;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class StartBorrowingCommand {
    private String borrowingId;
    private String employeeId;
    private String bookId;
}
