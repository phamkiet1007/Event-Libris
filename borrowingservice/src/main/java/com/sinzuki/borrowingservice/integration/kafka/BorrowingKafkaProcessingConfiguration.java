package com.sinzuki.borrowingservice.integration.kafka;

import org.axonframework.config.ConfigurerModule;
import org.axonframework.eventhandling.PropagatingErrorHandler;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "event-libris.kafka.enabled", havingValue = "true")
public class BorrowingKafkaProcessingConfiguration {
    public static final String PROCESSING_GROUP = "borrowing-kafka";

    @Bean
    ConfigurerModule borrowingKafkaErrorHandlers() {
        return configurer -> configurer.eventProcessing()
                .registerListenerInvocationErrorHandler(
                        PROCESSING_GROUP, configuration -> PropagatingErrorHandler.instance()
                )
                .registerErrorHandler(
                        PROCESSING_GROUP, configuration -> PropagatingErrorHandler.instance()
                );
    }
}
