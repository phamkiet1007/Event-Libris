package com.sinzuki.employeeservice.command.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import com.sinzuki.employeeservice.command.command.CreateEmployeeCommand;
import com.sinzuki.employeeservice.command.command.DeleteEmployeeCommand;
import com.sinzuki.employeeservice.command.command.UpdateEmployeeCommand;
import com.sinzuki.employeeservice.command.model.CreateEmployeeModel;
import com.sinzuki.employeeservice.command.model.UpdateEmployeeModel;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@ApiResponse(responseCode = "401", description = "Missing or invalid bearer token", content = @Content)
@ApiResponse(responseCode = "403", description = "Insufficient role or required identity claim", content = @Content)
@RestController
@RequestMapping("/api/v1/employees")
public class EmployeeCommandController {
    @Autowired
    private CommandGateway commandGateway;

    @PostMapping
    @Operation(summary = "Create an employee", description = "ADMIN.")
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Bean Validation failed. The JSON object maps field names to error messages.",
            content = @Content(mediaType = "application/json",
                    schema = @Schema(type = "object", additionalPropertiesSchema = String.class)))
    public String addEmployee(@Valid @RequestBody CreateEmployeeModel model){
        CreateEmployeeCommand command = new CreateEmployeeCommand(
                UUID.randomUUID().toString(),
                model.getFirstName(),
                model.getLastName(),
                model.getKin(),
                false
                );

        return commandGateway.sendAndWait(command);
    }

    @PutMapping("/{employeeId}")
    @Operation(summary = "Update an employee", description = "ADMIN.")
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Bean Validation failed. The JSON object maps field names to error messages.",
            content = @Content(mediaType = "application/json",
                    schema = @Schema(type = "object", additionalPropertiesSchema = String.class)))
    public String updateEmployee(@PathVariable String employeeId, @Valid @RequestBody UpdateEmployeeModel model){
        UpdateEmployeeCommand command = new UpdateEmployeeCommand(
                employeeId,
                model.getFirstName(),
                model.getLastName(),
                model.getKin(),
                model.getIsDisciplined()
        );

        return commandGateway.sendAndWait(command);
    }

    @DeleteMapping("/{employeeId}")
    @Operation(summary = "Delete an employee", description = "ADMIN.")
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    public String deleteEmployee(@PathVariable String employeeId){
        DeleteEmployeeCommand command = new DeleteEmployeeCommand(employeeId);
        return commandGateway.sendAndWait(command);
    }
}
