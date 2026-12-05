package com.sinzuki.borrowingservice.query;

public class GetAllBorrowingsQuery {
    private String employeeId;

    public GetAllBorrowingsQuery() {
    }

    public GetAllBorrowingsQuery(String employeeId) {
        this.employeeId = employeeId;
    }

    public String getEmployeeId() {
        return employeeId;
    }
}
