package com.sinzuki.borrowingservice.query.model;

import com.sinzuki.borrowingservice.domain.BorrowingStatus;

public record BorrowingSubmissionResponse(String borrowingId, BorrowingStatus status) {
}
