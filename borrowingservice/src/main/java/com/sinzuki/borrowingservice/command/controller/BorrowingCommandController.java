package com.sinzuki.borrowingservice.command.controller;

import com.sinzuki.borrowingservice.command.RequestReturnCommand;
import com.sinzuki.borrowingservice.command.StartBorrowingCommand;
import com.sinzuki.borrowingservice.command.model.BorrowingRequestModel;
import com.sinzuki.borrowingservice.domain.BorrowingStatus;
import com.sinzuki.borrowingservice.query.model.BorrowingSubmissionResponse;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/borrowings")
public class BorrowingCommandController {
    private final CommandGateway commandGateway;

    public BorrowingCommandController(CommandGateway commandGateway) {
        this.commandGateway = commandGateway;
    }

    @PostMapping
    public ResponseEntity<BorrowingSubmissionResponse> borrow(@Valid @RequestBody BorrowingRequestModel model) {
        String borrowingId = UUID.randomUUID().toString();
        commandGateway.sendAndWait(new StartBorrowingCommand(
                borrowingId,
                model.getEmployeeId(),
                model.getBookId()
        ));
        return ResponseEntity.accepted().body(
                new BorrowingSubmissionResponse(borrowingId, BorrowingStatus.PENDING)
        );
    }

    @PostMapping("/{borrowingId}/return")
    public ResponseEntity<BorrowingSubmissionResponse> returnBook(@PathVariable String borrowingId) {
        commandGateway.sendAndWait(new RequestReturnCommand(borrowingId));
        return ResponseEntity.accepted().body(
                new BorrowingSubmissionResponse(borrowingId, BorrowingStatus.RETURN_PENDING)
        );
    }
}
