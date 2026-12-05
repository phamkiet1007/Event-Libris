package com.sinzuki.employeeservice.query.projection;

import com.sinzuki.employeeservice.command.data.Employee;
import com.sinzuki.employeeservice.command.data.EmployeeRepository;
import com.sinzuki.employeeservice.query.model.EmployeeResponseModel;
import com.sinzuki.employeeservice.query.queries.GetAllEmployeesQuery;
import com.sinzuki.employeeservice.query.queries.GetEmployeeDetailQuery;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class EmployeeProjection {

    private final EmployeeRepository employeeRepository;

    public EmployeeProjection(EmployeeRepository employeeRepository) {
        this.employeeRepository = employeeRepository;
    }

    @QueryHandler
    public List<EmployeeResponseModel> handle(GetAllEmployeesQuery query) {
        return employeeRepository.findAll().stream()
                .map(this::toResponseModel)
                .toList();
    }

    @QueryHandler
    public Optional<EmployeeResponseModel> handle(GetEmployeeDetailQuery query) {
        return employeeRepository.findById(query.getId())
                .map(this::toResponseModel);
    }

    private EmployeeResponseModel toResponseModel(Employee employee) {
        EmployeeResponseModel response = new EmployeeResponseModel();
        BeanUtils.copyProperties(employee, response);
        return response;
    }
}
