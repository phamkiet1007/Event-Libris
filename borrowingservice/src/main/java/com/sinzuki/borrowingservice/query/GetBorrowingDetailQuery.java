package com.sinzuki.borrowingservice.query;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class GetBorrowingDetailQuery {
    private final String borrowingId;
}
