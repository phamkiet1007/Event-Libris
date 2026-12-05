package com.sinzuki.bookservice.query.controller;

import com.sinzuki.commonservice.model.ErrorMessage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import com.sinzuki.bookservice.query.model.BookResponseModel;
import com.sinzuki.bookservice.query.queries.GetAllBookQuery;
import com.sinzuki.bookservice.query.queries.GetBookDetailQuery;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

@ApiResponse(responseCode = "401", description = "Missing or invalid bearer token", content = @Content)
@ApiResponse(responseCode = "403", description = "Insufficient role or required identity claim", content = @Content)
@RestController
@RequestMapping("/api/v1/books")
public class BookQueryController {

    private final QueryGateway queryGateway;

    public BookQueryController(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @GetMapping
    @Operation(summary = "List books", description = "USER or ADMIN.")
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    public List<BookResponseModel> getAllBooks() {
        GetAllBookQuery query = new GetAllBookQuery();
        List<BookResponseModel> result = queryGateway.query(query, ResponseTypes.multipleInstancesOf(BookResponseModel.class)).join();
        return result;
    }

    @GetMapping("/{bookId}")
    @Operation(summary = "Get a book", description = "USER or ADMIN.")
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Book not found",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorMessage.class)))
    public BookResponseModel getBookDetail(@PathVariable String bookId) {
        GetBookDetailQuery query = new GetBookDetailQuery(bookId);
        Optional<BookResponseModel> result = queryGateway.query(
                query,
                ResponseTypes.optionalInstanceOf(BookResponseModel.class)
        ).join();
        return result.orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Book not found: " + bookId
        ));
    }
}
