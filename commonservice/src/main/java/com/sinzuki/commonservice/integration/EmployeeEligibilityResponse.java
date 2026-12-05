package com.sinzuki.commonservice.integration;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class EmployeeEligibilityResponse {
    private boolean found;
    private boolean eligible;
}
