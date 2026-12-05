package com.sinzuki.borrowingservice.query.projection;

import com.sinzuki.borrowingservice.command.event.BorrowingApprovedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingRejectedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingRequestedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingReturnRequestedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingReturnedEvent;
import com.sinzuki.borrowingservice.domain.BorrowingStatus;
import com.sinzuki.borrowingservice.query.data.Borrowing;
import com.sinzuki.borrowingservice.query.data.BorrowingRepository;
import com.sinzuki.borrowingservice.query.model.BorrowingResponseModel;
import com.sinzuki.borrowingservice.query.GetAllBorrowingsQuery;
import com.sinzuki.borrowingservice.query.GetBorrowingDetailQuery;
import jakarta.persistence.EntityNotFoundException;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class BorrowingProjection {
    private final BorrowingRepository repository;

    public BorrowingProjection(BorrowingRepository repository) {
        this.repository = repository;
    }

    @EventHandler
    public void on(BorrowingRequestedEvent event) {
        repository.save(new Borrowing(
                event.getBorrowingId(),
                event.getEmployeeId(),
                event.getBookId(),
                BorrowingStatus.PENDING,
                null
        ));
    }

    @EventHandler
    public void on(BorrowingApprovedEvent event) {
        Borrowing borrowing = getRequired(event.getBorrowingId());
        borrowing.setStatus(BorrowingStatus.BORROWED);
        borrowing.setReason(null);
        repository.save(borrowing);
    }

    @EventHandler
    public void on(BorrowingRejectedEvent event) {
        Borrowing borrowing = getRequired(event.getBorrowingId());
        borrowing.setStatus(BorrowingStatus.REJECTED);
        borrowing.setReason(event.getReason());
        repository.save(borrowing);
    }

    @EventHandler
    public void on(BorrowingReturnRequestedEvent event) {
        Borrowing borrowing = getRequired(event.getBorrowingId());
        borrowing.setStatus(BorrowingStatus.RETURN_PENDING);
        repository.save(borrowing);
    }

    @EventHandler
    public void on(BorrowingReturnedEvent event) {
        Borrowing borrowing = getRequired(event.getBorrowingId());
        borrowing.setStatus(BorrowingStatus.RETURNED);
        repository.save(borrowing);
    }

    @QueryHandler
    public List<BorrowingResponseModel> handle(GetAllBorrowingsQuery query) {
        List<Borrowing> borrowings = query.getEmployeeId() == null
                ? repository.findAll()
                : repository.findAllByEmployeeId(query.getEmployeeId());
        return borrowings.stream()
                .map(this::toResponse)
                .toList();
    }

    @QueryHandler
    public Optional<BorrowingResponseModel> handle(GetBorrowingDetailQuery query) {
        return repository.findById(query.getBorrowingId())
                .map(this::toResponse);
    }

    private Borrowing getRequired(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Borrowing not found: " + id));
    }

    private BorrowingResponseModel toResponse(Borrowing borrowing) {
        return new BorrowingResponseModel(
                borrowing.getId(),
                borrowing.getEmployeeId(),
                borrowing.getBookId(),
                borrowing.getStatus(),
                borrowing.getReason()
        );
    }
}
