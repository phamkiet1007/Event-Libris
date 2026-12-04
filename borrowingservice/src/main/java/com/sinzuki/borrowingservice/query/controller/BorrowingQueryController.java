package com.sinzuki.borrowingservice.query.controller;

import com.sinzuki.borrowingservice.query.GetAllBorrowingsQuery;
import com.sinzuki.borrowingservice.query.GetBorrowingDetailQuery;
import com.sinzuki.borrowingservice.query.model.BorrowingResponseModel;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.http.HttpStatus;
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
    public List<BorrowingResponseModel> getAll() {
        return queryGateway.query(
                new GetAllBorrowingsQuery(),
                ResponseTypes.multipleInstancesOf(BorrowingResponseModel.class)
        ).join();
    }

    @GetMapping("/{borrowingId}")
    public BorrowingResponseModel getById(@PathVariable String borrowingId) {
        Optional<BorrowingResponseModel> result = queryGateway.query(
                new GetBorrowingDetailQuery(borrowingId),
                ResponseTypes.optionalInstanceOf(BorrowingResponseModel.class)
        ).join();
        return result.orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Borrowing not found: " + borrowingId
        ));
    }
}
