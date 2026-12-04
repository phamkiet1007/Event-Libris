package com.sinzuki.borrowingservice.command;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class RejectBorrowingCommand {
    @TargetAggregateIdentifier
    private String borrowingId;
    private String reason;
}
