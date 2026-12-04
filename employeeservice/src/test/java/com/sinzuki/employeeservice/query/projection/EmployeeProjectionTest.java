package com.sinzuki.employeeservice.query.projection;

import com.sinzuki.employeeservice.command.data.Employee;
import com.sinzuki.employeeservice.command.data.EmployeeRepository;
import com.sinzuki.employeeservice.query.model.EmployeeResponseModel;
import com.sinzuki.employeeservice.query.queries.GetEmployeeDetailQuery;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EmployeeProjectionTest {

    @Test
    void detailQueryMapsEmployeeToResponse() {
        EmployeeRepository repository = mock(EmployeeRepository.class);
        when(repository.findById("employee-1"))
                .thenReturn(Optional.of(new Employee("employee-1", "Kiet", "Pham", "kin", false)));
        EmployeeProjection projection = new EmployeeProjection(repository);

        EmployeeResponseModel response = projection.handle(new GetEmployeeDetailQuery("employee-1")).orElseThrow();

        assertEquals("employee-1", response.getId());
        assertEquals("Kiet", response.getFirstName());
        assertEquals("Pham", response.getLastName());
        assertEquals("kin", response.getKin());
        assertEquals(false, response.getIsDisciplined());
    }

    @Test
    void missingEmployeeReturnsEmptyResult() {
        EmployeeRepository repository = mock(EmployeeRepository.class);
        when(repository.findById("missing")).thenReturn(Optional.empty());
        EmployeeProjection projection = new EmployeeProjection(repository);

        assertEquals(Optional.empty(), projection.handle(new GetEmployeeDetailQuery("missing")));
    }
}
