package com.sinzuki.borrowingservice.command.model;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class BorrowingRequestModel {
    @NotBlank
    private String employeeId;

    @NotBlank
    private String bookId;
}
