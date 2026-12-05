package com.sinzuki.borrowingservice.query.controller;

import com.sinzuki.borrowingservice.query.GetAllBorrowingsQuery;
import com.sinzuki.borrowingservice.query.GetBorrowingDetailQuery;
import com.sinzuki.borrowingservice.query.model.BorrowingResponseModel;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/borrowings")
public class BorrowingQueryController {
    private final QueryGateway queryGateway;

    public BorrowingQueryController(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @GetMapping
    public List<BorrowingResponseModel> getAll(
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication
    ) {
        return queryGateway.query(
                new GetAllBorrowingsQuery(isAdmin(authentication) ? null : requireEmployeeId(jwt)),
                ResponseTypes.multipleInstancesOf(BorrowingResponseModel.class)
        ).join();
    }

    @GetMapping("/{borrowingId}")
    public BorrowingResponseModel getById(
            @PathVariable String borrowingId,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication
    ) {
        Optional<BorrowingResponseModel> result = queryGateway.query(
                new GetBorrowingDetailQuery(borrowingId),
                ResponseTypes.optionalInstanceOf(BorrowingResponseModel.class)
        ).join();
        BorrowingResponseModel borrowing = result.orElseThrow(() -> notFound(borrowingId));
        if (!isAdmin(authentication) && !requireEmployeeId(jwt).equals(borrowing.getEmployeeId())) {
            throw notFound(borrowingId);
        }
        return borrowing;
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private String requireEmployeeId(Jwt jwt) {
        String employeeId = jwt.getClaimAsString("employeeId");
        if (employeeId == null || employeeId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Token has no employeeId claim");
        }
        return employeeId;
    }

    private ResponseStatusException notFound(String borrowingId) {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Borrowing not found: " + borrowingId
        );
    }
}
