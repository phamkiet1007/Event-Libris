package com.sinzuki.employeeservice.query.projection;

import com.sinzuki.employeeservice.command.data.Employee;
import com.sinzuki.employeeservice.command.data.EmployeeRepository;
import com.sinzuki.employeeservice.query.model.EmployeeResponseModel;
import com.sinzuki.employeeservice.query.queries.GetEmployeeDetailQuery;
import com.sinzuki.commonservice.integration.EmployeeEligibilityResponse;
import com.sinzuki.commonservice.integration.GetEmployeeEligibilityQuery;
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

    @Test
    void eligibilityRequiresExistingDisciplinedEmployee() {
        EmployeeRepository repository = mock(EmployeeRepository.class);
        when(repository.findById("eligible"))
                .thenReturn(Optional.of(new Employee("eligible", "A", "B", "kin", true)));
        when(repository.findById("not-disciplined"))
                .thenReturn(Optional.of(new Employee("not-disciplined", "C", "D", "kin", false)));
        when(repository.findById("missing")).thenReturn(Optional.empty());
        EmployeeProjection projection = new EmployeeProjection(repository);

        EmployeeEligibilityResponse eligible =
                projection.handle(new GetEmployeeEligibilityQuery("eligible"));
        assertEquals(true, eligible.isFound());
        assertEquals(true, eligible.isEligible());

        EmployeeEligibilityResponse notDisciplined =
                projection.handle(new GetEmployeeEligibilityQuery("not-disciplined"));
        assertEquals(true, notDisciplined.isFound());
        assertEquals(false, notDisciplined.isEligible());

        EmployeeEligibilityResponse missing =
                projection.handle(new GetEmployeeEligibilityQuery("missing"));
        assertEquals(false, missing.isFound());
        assertEquals(false, missing.isEligible());
    }
}
