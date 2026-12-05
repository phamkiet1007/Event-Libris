package com.sinzuki.borrowingservice.command.controller;

import com.sinzuki.borrowingservice.command.RequestReturnCommand;
import com.sinzuki.borrowingservice.command.StartBorrowingCommand;
import com.sinzuki.borrowingservice.command.model.BorrowingRequestModel;
import com.sinzuki.borrowingservice.domain.BorrowingStatus;
import com.sinzuki.borrowingservice.query.GetBorrowingDetailQuery;
import com.sinzuki.borrowingservice.query.model.BorrowingResponseModel;
import com.sinzuki.borrowingservice.query.model.BorrowingSubmissionResponse;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/borrowings")
public class BorrowingCommandController {
    private final CommandGateway commandGateway;
    private final QueryGateway queryGateway;

    public BorrowingCommandController(CommandGateway commandGateway, QueryGateway queryGateway) {
        this.commandGateway = commandGateway;
        this.queryGateway = queryGateway;
    }

    @PostMapping
    public ResponseEntity<BorrowingSubmissionResponse> borrow(
            @Valid @RequestBody BorrowingRequestModel model,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication
    ) {
        String employeeId = resolveEmployeeId(model, jwt, authentication);
        String borrowingId = UUID.randomUUID().toString();
        commandGateway.sendAndWait(new StartBorrowingCommand(
                borrowingId,
                employeeId,
                model.getBookId()
        ));
        return ResponseEntity.accepted().body(
                new BorrowingSubmissionResponse(borrowingId, BorrowingStatus.PENDING)
        );
    }

    @PostMapping("/{borrowingId}/return")
    public ResponseEntity<BorrowingSubmissionResponse> returnBook(
            @PathVariable String borrowingId,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication
    ) {
        if (!isAdmin(authentication)) {
            BorrowingResponseModel borrowing = findBorrowing(borrowingId)
                    .orElseThrow(() -> notFound(borrowingId));
            requireOwner(borrowing, jwt);
        }
        commandGateway.sendAndWait(new RequestReturnCommand(borrowingId));
        return ResponseEntity.accepted().body(
                new BorrowingSubmissionResponse(borrowingId, BorrowingStatus.RETURN_PENDING)
        );
    }

    private String resolveEmployeeId(
            BorrowingRequestModel model,
            Jwt jwt,
            Authentication authentication
    ) {
        if (isAdmin(authentication)) {
            if (model.getEmployeeId() == null || model.getEmployeeId().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "employeeId is required for ADMIN");
            }
            return model.getEmployeeId();
        }

        String employeeId = jwt.getClaimAsString("employeeId");
        if (employeeId == null || employeeId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Token has no employeeId claim");
        }
        if (model.getEmployeeId() != null && !employeeId.equals(model.getEmployeeId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot borrow on behalf of another employee");
        }
        return employeeId;
    }

    private Optional<BorrowingResponseModel> findBorrowing(String borrowingId) {
        return queryGateway.query(
                new GetBorrowingDetailQuery(borrowingId),
                ResponseTypes.optionalInstanceOf(BorrowingResponseModel.class)
        ).join();
    }

    private void requireOwner(BorrowingResponseModel borrowing, Jwt jwt) {
        String employeeId = jwt.getClaimAsString("employeeId");
        if (employeeId == null || !employeeId.equals(borrowing.getEmployeeId())) {
            throw notFound(borrowing.getId());
        }
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private ResponseStatusException notFound(String borrowingId) {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Borrowing not found: " + borrowingId
        );
    }
}
