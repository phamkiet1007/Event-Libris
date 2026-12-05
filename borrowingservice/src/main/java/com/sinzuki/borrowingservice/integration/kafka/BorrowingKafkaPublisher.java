package com.sinzuki.borrowingservice.integration.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sinzuki.borrowingservice.command.event.BorrowingApprovedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingReturnedEvent;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.EventMessage;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutionException;

@Component
@ConditionalOnProperty(name = "event-libris.kafka.enabled", havingValue = "true")
@ProcessingGroup(BorrowingKafkaProcessingConfiguration.PROCESSING_GROUP)
public class BorrowingKafkaPublisher {
    static final String BORROWED_TOPIC = "book-borrowed-topic";
    static final String RETURNED_TOPIC = "book-returned-topic";

    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper objectMapper;

    public BorrowingKafkaPublisher(KafkaTemplate<String, String> kafka, ObjectMapper objectMapper) {
        this.kafka = kafka;
        this.objectMapper = objectMapper;
    }

    @EventHandler
    public void on(BorrowingApprovedEvent event, EventMessage<?> message)
            throws JsonProcessingException, ExecutionException, InterruptedException {
        publish(BORROWED_TOPIC, "BookBorrowedEvent", message,
                event.getBorrowingId(), event.getEmployeeId(), event.getBookId());
    }

    @EventHandler
    public void on(BorrowingReturnedEvent event, EventMessage<?> message)
            throws JsonProcessingException, ExecutionException, InterruptedException {
        publish(RETURNED_TOPIC, "BookReturnedEvent", message,
                event.getBorrowingId(), event.getEmployeeId(), event.getBookId());
    }

    private void publish(String topic, String eventType, EventMessage<?> message,
                         String borrowingId, String employeeId, String bookId)
            throws JsonProcessingException, ExecutionException, InterruptedException {
        BorrowingIntegrationEvent event = new BorrowingIntegrationEvent(
                1, message.getIdentifier(), eventType, message.getTimestamp(), borrowingId, employeeId, bookId
        );

        // Keep the Axon token behind this event until Kafka acknowledges the record.
        kafka.send(topic, borrowingId, objectMapper.writeValueAsString(event)).get();
    }
}
