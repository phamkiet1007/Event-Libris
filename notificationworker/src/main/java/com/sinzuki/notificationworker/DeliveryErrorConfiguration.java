package com.sinzuki.notificationworker;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

import java.util.concurrent.TimeUnit;

@Configuration
class DeliveryErrorConfiguration {
    private static final Logger logger = LoggerFactory.getLogger(DeliveryErrorConfiguration.class);

    @Bean
    DefaultErrorHandler deliveryErrorHandler(KafkaTemplate<String, String> kafka, ObjectMapper mapper,
            EmailDeliveryLedger ledger, @Value("${notification.retry-delay-ms}") long retryDelayMs) {
        var handler = new DefaultErrorHandler((record, error) -> recover(kafka, mapper, ledger, record, error),
                new FixedBackOff(retryDelayMs, 2));
        handler.addNotRetryableExceptions(PermanentDeliveryFailure.class);
        handler.setResetStateOnExceptionChange(false);
        return handler;
    }

    private void recover(KafkaTemplate<String, String> kafka, ObjectMapper mapper, EmailDeliveryLedger ledger,
            ConsumerRecord<?, ?> record, Exception error) {
        BorrowingEmailEvent event = null;
        try {
            event = BorrowingEmailEvent.read(mapper, record);
        } catch (PermanentDeliveryFailure ignored) {
            // Retain coordinates only for malformed or unsupported input.
        }
        String reason = reason(error);
        var deadLetter = new DeadLetter(record.topic(), record.partition(), record.offset(), reason, event);
        String key = event == null ? null : event.eventId();
        try {
            kafka.send(record.topic() + "-dlt", key, mapper.writeValueAsString(deadLetter))
                    .get(20, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new RetryableDeliveryFailure("Dead-letter publication interrupted");
        } catch (Exception exception) {
            throw new RetryableDeliveryFailure("Dead-letter publication failed");
        }

        if (event != null) {
            ledger.register(key);
            ledger.fail(key);
        }
        logger.warn("Email delivery routed to dead-letter topic={} partition={} offset={} reason={}",
                record.topic(), record.partition(), record.offset(), reason);
    }

    private String reason(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof PermanentDeliveryFailure || cause instanceof RetryableDeliveryFailure) {
                return cause.getMessage();
            }
        }
        return "Worker infrastructure failure";
    }

    private record DeadLetter(String originalTopic, int originalPartition, long originalOffset,
                              String reason, BorrowingEmailEvent event) {
    }
}
