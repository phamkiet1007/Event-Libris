package com.sinzuki.borrowingservice.query.controller;

import com.sinzuki.commonservice.model.ErrorMessage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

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

@ApiResponse(responseCode = "401", description = "Missing or invalid bearer token", content = @Content)
@ApiResponse(responseCode = "403", description = "Insufficient role or required identity claim", content = @Content)
@RestController
@RequestMapping("/api/v1/borrowings")
public class BorrowingQueryController {
    private final QueryGateway queryGateway;

    public BorrowingQueryController(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @GetMapping
    @Operation(summary = "List borrowings", description = "USER sees borrowings for the signed employeeId claim. ADMIN sees all borrowings.")
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    public List<BorrowingResponseModel> getAll(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt,
            Authentication authentication
    ) {
        return queryGateway.query(
                new GetAllBorrowingsQuery(isAdmin(authentication) ? null : requireEmployeeId(jwt)),
                ResponseTypes.multipleInstancesOf(BorrowingResponseModel.class)
        ).join();
    }

    @GetMapping("/{borrowingId}")
    @Operation(summary = "Get the current borrowing status", description = "USER can read their own borrowing. ADMIN can read any borrowing. The read model can lag after submission.")
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Borrowing absent from the read model or inaccessible to the caller",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorMessage.class)))
    public BorrowingResponseModel getById(
            @PathVariable String borrowingId,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt,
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
