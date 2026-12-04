package com.sinzuki.employeeservice.query.controller;

import com.sinzuki.employeeservice.query.model.EmployeeResponseModel;
import com.sinzuki.employeeservice.query.queries.GetAllEmployeesQuery;
import com.sinzuki.employeeservice.query.queries.GetEmployeeDetailQuery;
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

@RestController
@RequestMapping("/api/v1/employees")
public class EmployeeQueryController {

    private final QueryGateway queryGateway;

    public EmployeeQueryController(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @GetMapping
    public List<EmployeeResponseModel> getAllEmployees() {
        return queryGateway.query(
                new GetAllEmployeesQuery(),
                ResponseTypes.multipleInstancesOf(EmployeeResponseModel.class)
        ).join();
    }

    @GetMapping("/{employeeId}")
    public EmployeeResponseModel getEmployeeDetail(@PathVariable String employeeId) {
        Optional<EmployeeResponseModel> result = queryGateway.query(
                new GetEmployeeDetailQuery(employeeId),
                ResponseTypes.optionalInstanceOf(EmployeeResponseModel.class)
        ).join();
        return result.orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Employee not found: " + employeeId
        ));
    }
}
