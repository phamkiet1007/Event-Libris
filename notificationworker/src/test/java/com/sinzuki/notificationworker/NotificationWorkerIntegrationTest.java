package com.sinzuki.notificationworker;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.mail.internet.InternetAddress;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.eclipse.angus.mail.smtp.SMTPAddressFailedException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static com.sinzuki.notificationworker.BorrowingEmailEvent.BORROWED_TOPIC;
import static com.sinzuki.notificationworker.BorrowingEmailEvent.RETURNED_TOPIC;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:email-worker;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "notification.retry-delay-ms=50",
        "management.health.mail.enabled=false"
})
@EmbeddedKafka(partitions = 1, topics = {BORROWED_TOPIC, RETURNED_TOPIC,
        BORROWED_TOPIC + "-dlt", RETURNED_TOPIC + "-dlt"})
class NotificationWorkerIntegrationTest {
    @Autowired private EmbeddedKafkaBroker broker;
    @Autowired private KafkaTemplate<String, String> kafka;
    @Autowired private JdbcClient jdbc;
    @Autowired private ObjectMapper mapper;
    @MockitoBean private NotificationRecipientClient recipients;
    @MockitoBean private JavaMailSender sender;

    @Test
    void handlesReplayConsentTransientRejectionPermanentRejectionAndUnconfirmedDelivery() throws Exception {
        var borrowed = event("borrowed", "BookBorrowedEvent");
        var returned = event("returned", "BookReturnedEvent");
        var skipped = event("skipped", "BookBorrowedEvent");
        var rejected = event("rejected", "BookBorrowedEvent");
        var uncertain = event("uncertain", "BookBorrowedEvent");
        when(recipients.find(borrowed)).thenReturn(Optional.of("borrowed@example.test"));
        when(recipients.find(returned)).thenReturn(Optional.of("returned@example.test"));
        when(recipients.find(skipped)).thenReturn(Optional.empty());
        when(recipients.find(rejected)).thenReturn(Optional.of("rejected@example.test"));
        var returnAttempts = new java.util.concurrent.atomic.AtomicInteger();
        doAnswer(invocation -> {
            SimpleMailMessage message = invocation.getArgument(0);
            String address = message.getTo()[0];
            assertThat(message.getText()).contains("book-1", "borrowing-1");
            if (address.equals("returned@example.test")) {
                assertThat(message.getSubject()).contains("returned");
                assertThat(message.getText()).contains("returned successfully");
                if (returnAttempts.incrementAndGet() == 1) {
                    throw smtpError(message, address, 450);
                }
            } else if (address.equals("rejected@example.test")) {
                throw smtpError(message, address, 550);
            } else {
                assertThat(address).isEqualTo("borrowed@example.test");
                assertThat(message.getText()).contains("approved");
            }
            return null;
        }).when(sender).send(any(SimpleMailMessage.class));

        jdbc.sql("INSERT INTO notifications.email_deliveries (event_id, status, attempts) VALUES ('uncertain', 'SENDING', 1)")
                .update();

        publish(BORROWED_TOPIC, borrowed);
        publish(BORROWED_TOPIC, borrowed);
        publish(RETURNED_TOPIC, returned);
        publish(BORROWED_TOPIC, skipped);
        publish(BORROWED_TOPIC, rejected);
        publish(BORROWED_TOPIC, uncertain);

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            assertDelivery("borrowed", "SENT", 1);
            assertDelivery("returned", "SENT", 2);
            assertDelivery("skipped", "SKIPPED", 0);
            assertDelivery("rejected", "FAILED", 1);
            assertDelivery("uncertain", "FAILED", 1);
        });
        verify(recipients, never()).find(uncertain);

        var factory = new DefaultKafkaConsumerFactory<>(
                KafkaTestUtils.consumerProps("email-dead-letter-verifier", "false", broker),
                new StringDeserializer(), new StringDeserializer());
        try (var consumer = factory.createConsumer()) {
            var partition = new TopicPartition(BORROWED_TOPIC + "-dlt", 0);
            consumer.assign(List.of(partition));
            consumer.seekToBeginning(List.of(partition));
            var records = KafkaTestUtils.getRecords(consumer, Duration.ofSeconds(10), 2);
            assertThat(records.records(partition)).extracting(record -> record.key())
                    .containsExactly("rejected", "uncertain");
            assertThat(records.records(partition)).allSatisfy(record ->
                    assertThat(record.value()).contains("originalTopic", "reason", "event")
                            .doesNotContain("@example.test", "private smtp reply"));
        }
    }

    private BorrowingEmailEvent event(String id, String type) {
        return new BorrowingEmailEvent(1, id, type, Instant.parse("2026-12-05T10:00:00Z"),
                "borrowing-1", "employee-1", "book-1");
    }

    private void publish(String topic, BorrowingEmailEvent event) throws Exception {
        kafka.send(topic, event.borrowingId(), mapper.writeValueAsString(event)).get(10, TimeUnit.SECONDS);
    }

    private void assertDelivery(String eventId, String status, int attempts) {
        var rows = jdbc.sql("SELECT status, attempts FROM notifications.email_deliveries WHERE event_id = :id")
                .param("id", eventId).query().listOfRows();
        assertThat(rows).hasSize(1);
        var row = rows.getFirst();
        assertThat(row.get("STATUS")).isEqualTo(status);
        assertThat(row.get("ATTEMPTS")).isEqualTo(attempts);
    }

    private MailSendException smtpError(SimpleMailMessage message, String address, int code) throws Exception {
        return new MailSendException(Map.of(message,
                new SMTPAddressFailedException(new InternetAddress(address), "RCPT TO", code, "private smtp reply")));
    }
}
