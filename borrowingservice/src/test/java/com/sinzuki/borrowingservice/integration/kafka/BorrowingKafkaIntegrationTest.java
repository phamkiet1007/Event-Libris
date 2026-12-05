package com.sinzuki.borrowingservice.integration.kafka;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sinzuki.borrowingservice.command.event.BorrowingApprovedEvent;
import com.sinzuki.borrowingservice.command.event.BorrowingReturnedEvent;
import com.sinzuki.borrowingservice.domain.BorrowingStatus;
import com.sinzuki.borrowingservice.notification.data.BorrowingNotificationRepository;
import com.sinzuki.borrowingservice.query.data.Borrowing;
import com.sinzuki.borrowingservice.query.data.BorrowingRepository;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.axonframework.config.Configuration;
import org.axonframework.eventhandling.EventBus;
import org.axonframework.eventhandling.EventMessage;
import org.axonframework.eventhandling.EventTrackerStatus;
import org.axonframework.eventhandling.GenericEventMessage;
import org.axonframework.eventhandling.TrackingEventProcessor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static com.sinzuki.borrowingservice.integration.kafka.BorrowingKafkaPublisher.BORROWED_TOPIC;
import static com.sinzuki.borrowingservice.integration.kafka.BorrowingKafkaPublisher.RETURNED_TOPIC;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(properties = {
        "axon.axonserver.enabled=false",
        "eureka.client.enabled=false",
        "spring.datasource.url=jdbc:h2:mem:borrowingKafkaTest",
        "event-libris.kafka.enabled=true",
        "spring.kafka.producer.properties.max.block.ms=1000"
})
@EmbeddedKafka(topics = RETURNED_TOPIC, partitions = 1,
        brokerProperties = "auto.create.topics.enable=false")
class BorrowingKafkaIntegrationTest {
    @Autowired
    private EmbeddedKafkaBroker broker;
    @Autowired
    private EventBus eventBus;
    @Autowired
    private BorrowingRepository borrowings;
    @Autowired
    private BorrowingNotificationRepository notifications;
    @Autowired
    private BorrowingKafkaPublisher publisher;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private Configuration axon;

    @Test
    void retriesMissingTopicWhileBorrowingAndInboxContinueAndPreservesReplayIdentity() throws Exception {
        String borrowingId = "borrowing-1";
        BorrowingApprovedEvent approval = new BorrowingApprovedEvent(borrowingId, "employee-1", "book-1");
        Instant occurredAt = Instant.parse("2026-12-05T00:00:00.123Z");
        EventMessage<BorrowingApprovedEvent> approved =
                new GenericEventMessage<>("approved-event", approval, Map.of(), occurredAt);
        EventMessage<BorrowingReturnedEvent> returned = new GenericEventMessage<>(
                "returned-event", new BorrowingReturnedEvent(borrowingId, "employee-1", "book-1"),
                Map.of(), occurredAt.plusSeconds(1)
        );
        borrowings.save(new Borrowing(borrowingId, "employee-1", "book-1", BorrowingStatus.PENDING, null));
        eventBus.publish(approved, returned);

        var processor = axon.eventProcessingConfiguration()
                .eventProcessor(BorrowingKafkaProcessingConfiguration.PROCESSING_GROUP, TrackingEventProcessor.class)
                .orElseThrow();
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            assertThat(processor.processingStatus().values()).anyMatch(EventTrackerStatus::isErrorState);
            assertThat(borrowings.findById(borrowingId).orElseThrow().getStatus())
                    .isEqualTo(BorrowingStatus.RETURNED);
            assertThat(notifications.findAllByEmployeeIdOrderByCreatedAtDesc("employee-1")).hasSize(2);
        });

        broker.addTopics(BORROWED_TOPIC);

        var consumerFactory = new DefaultKafkaConsumerFactory<>(
                KafkaTestUtils.consumerProps("borrowing-kafka-verifier", "false", broker),
                new StringDeserializer(), new StringDeserializer()
        );
        try (var borrowedConsumer = consumerFactory.createConsumer();
             var returnedConsumer = consumerFactory.createConsumer()) {
            var borrowedPartition = new TopicPartition(BORROWED_TOPIC, 0);
            var returnedPartition = new TopicPartition(RETURNED_TOPIC, 0);
            borrowedConsumer.assign(List.of(borrowedPartition));
            borrowedConsumer.seekToBeginning(List.of(borrowedPartition));
            returnedConsumer.assign(List.of(returnedPartition));
            returnedConsumer.seekToBeginning(List.of(returnedPartition));

            var borrowedRecord = KafkaTestUtils.getSingleRecord(borrowedConsumer, BORROWED_TOPIC, Duration.ofSeconds(25));
            var returnedRecord = KafkaTestUtils.getSingleRecord(returnedConsumer, RETURNED_TOPIC, Duration.ofSeconds(25));
            assertEnvelope(borrowedRecord, approved, "BookBorrowedEvent");
            assertEnvelope(returnedRecord, returned, "BookReturnedEvent");

            publisher.on(approval, approved);
            var replay = KafkaTestUtils.getSingleRecord(borrowedConsumer, BORROWED_TOPIC, Duration.ofSeconds(10));
            assertThat(replay.offset()).isGreaterThan(borrowedRecord.offset());
            assertThat(replay.value()).isEqualTo(borrowedRecord.value());
        }
    }

    private void assertEnvelope(ConsumerRecord<String, String> record, EventMessage<?> source, String eventType)
            throws Exception {
        assertThat(record.key()).isEqualTo("borrowing-1");
        assertThat(record.headers().toArray()).isEmpty();
        JsonNode event = objectMapper.readTree(record.value());
        assertThat(event).hasSize(7);
        assertThat(event.path("schemaVersion").asInt()).isEqualTo(1);
        assertThat(event.path("eventId").asText()).isEqualTo(source.getIdentifier());
        assertThat(event.path("eventType").asText()).isEqualTo(eventType);
        assertThat(event.path("occurredAt").asText()).isEqualTo(source.getTimestamp().toString());
        assertThat(event.path("borrowingId").asText()).isEqualTo("borrowing-1");
        assertThat(event.path("employeeId").asText()).isEqualTo("employee-1");
        assertThat(event.path("bookId").asText()).isEqualTo("book-1");
    }
}
