package com.sinzuki.bookservice.command.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import com.sinzuki.bookservice.command.command.CreateBookCommand;
import com.sinzuki.bookservice.command.command.DeleteBookCommand;
import com.sinzuki.bookservice.command.command.UpdateBookCommand;
import com.sinzuki.bookservice.command.model.BookRequestModel;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@ApiResponse(responseCode = "401", description = "Missing or invalid bearer token", content = @Content)
@ApiResponse(responseCode = "403", description = "Insufficient role or required identity claim", content = @Content)
@RestController
@RequestMapping("/api/v1/books")
public class BookCommandController {

    private final CommandGateway commandGateway;

    public BookCommandController(CommandGateway commandGateway) {
        this.commandGateway = commandGateway;
    }

    @PostMapping
    @Operation(summary = "Create a book", description = "ADMIN. New books are available for borrowing.")
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Bean Validation failed. The JSON object maps field names to error messages.",
            content = @Content(mediaType = "application/json",
                    schema = @Schema(type = "object", additionalPropertiesSchema = String.class)))
    public String addBook(@Valid @RequestBody BookRequestModel model) {
        CreateBookCommand command = new CreateBookCommand(
                UUID.randomUUID().toString(),
                model.getName(),
                model.getAuthor(),
                true
        );

        return commandGateway.sendAndWait(command);
    }

    @PutMapping("/{bookId}")
    @Operation(summary = "Update a book", description = "ADMIN.")
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Bean Validation failed. The JSON object maps field names to error messages.",
            content = @Content(mediaType = "application/json",
                    schema = @Schema(type = "object", additionalPropertiesSchema = String.class)))
    public String updateBook(@PathVariable String bookId, @Valid @RequestBody BookRequestModel model) {
        UpdateBookCommand command = new UpdateBookCommand(
                bookId,
                model.getName(),
                model.getAuthor(),
                model.getIsReady()
        );

        return commandGateway.sendAndWait(command);
    }

    @DeleteMapping("/{bookId}")
    @Operation(summary = "Delete a book", description = "ADMIN.")
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    public String deleteBook(@PathVariable String bookId) {
        DeleteBookCommand command = new DeleteBookCommand(bookId);
        return commandGateway.sendAndWait(command);
    }
}
