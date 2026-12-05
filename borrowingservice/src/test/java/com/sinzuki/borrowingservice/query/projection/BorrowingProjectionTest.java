package com.sinzuki.borrowingservice.query.projection;

import com.sinzuki.borrowingservice.command.event.BorrowingApprovedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingRejectedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingRequestedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingReturnRequestedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingReturnedEvent;
import com.sinzuki.borrowingservice.domain.BorrowingStatus;
import com.sinzuki.borrowingservice.query.data.Borrowing;
import com.sinzuki.borrowingservice.query.data.BorrowingRepository;
import com.sinzuki.borrowingservice.query.GetAllBorrowingsQuery;
import com.sinzuki.borrowingservice.query.GetBorrowingDetailQuery;
import com.sinzuki.borrowingservice.query.model.BorrowingResponseModel;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BorrowingProjectionTest {
    private final BorrowingRepository repository = mock(BorrowingRepository.class);
    private final BorrowingProjection projection = new BorrowingProjection(repository);

    @Test
    void requestCreatesPendingProjection() {
        BorrowingRequestedEvent event = new BorrowingRequestedEvent("borrowing-1", "employee-1", "book-1");

        projection.on(event);

        var saved = org.mockito.ArgumentCaptor.forClass(Borrowing.class);
        verify(repository).save(saved.capture());
        assertEquals("borrowing-1", saved.getValue().getId());
        assertEquals("employee-1", saved.getValue().getEmployeeId());
        assertEquals("book-1", saved.getValue().getBookId());
        assertEquals(BorrowingStatus.PENDING, saved.getValue().getStatus());
    }

    @Test
    void eventsAdvanceProjectionThroughReturn() {
        Borrowing borrowing = new Borrowing(
                "borrowing-1",
                "employee-1",
                "book-1",
                BorrowingStatus.PENDING,
                null
        );
        when(repository.findById("borrowing-1")).thenReturn(Optional.of(borrowing));

        projection.on(new BorrowingApprovedEvent("borrowing-1", "employee-1", "book-1"));
        assertEquals(BorrowingStatus.BORROWED, borrowing.getStatus());

        projection.on(new BorrowingReturnRequestedEvent("borrowing-1", "employee-1", "book-1"));
        assertEquals(BorrowingStatus.RETURN_PENDING, borrowing.getStatus());

        projection.on(new BorrowingReturnedEvent("borrowing-1", "employee-1", "book-1"));
        assertEquals(BorrowingStatus.RETURNED, borrowing.getStatus());
    }

    @Test
    void rejectedProjectionRetainsReason() {
        Borrowing borrowing = new Borrowing(
                "borrowing-1",
                "employee-1",
                "book-1",
                BorrowingStatus.PENDING,
                null
        );
        when(repository.findById("borrowing-1")).thenReturn(Optional.of(borrowing));

        projection.on(new BorrowingRejectedEvent(
                "borrowing-1",
                "employee-1",
                "book-1",
                "Employee is not eligible to borrow"
        ));

        assertEquals(BorrowingStatus.REJECTED, borrowing.getStatus());
        assertEquals("Employee is not eligible to borrow", borrowing.getReason());
    }

    @Test
    void queryReturnsMappedBorrowing() {
        when(repository.findAllByEmployeeId("employee-1")).thenReturn(List.of(new Borrowing(
                "borrowing-1",
                "employee-1",
                "book-1",
                BorrowingStatus.BORROWED,
                null
        )));

        List<BorrowingResponseModel> result = projection.handle(new GetAllBorrowingsQuery("employee-1"));

        assertEquals(1, result.size());
        assertEquals(BorrowingStatus.BORROWED, result.get(0).getStatus());
        assertEquals(Optional.empty(), projection.handle(new GetBorrowingDetailQuery("missing")));
    }
}
