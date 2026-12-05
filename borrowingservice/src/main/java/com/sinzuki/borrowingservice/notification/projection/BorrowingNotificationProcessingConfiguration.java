package com.sinzuki.borrowingservice.notification.projection;

import org.axonframework.config.ConfigurerModule;
import org.axonframework.eventhandling.PropagatingErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class BorrowingNotificationProcessingConfiguration {
    public static final String PROCESSING_GROUP = "borrowing-notifications";

    @Bean
    ConfigurerModule borrowingNotificationErrorHandlers() {
        return configurer -> configurer.eventProcessing()
                .registerListenerInvocationErrorHandler(
                        PROCESSING_GROUP,
                        configuration -> PropagatingErrorHandler.instance()
                )
                .registerErrorHandler(
                        PROCESSING_GROUP,
                        configuration -> PropagatingErrorHandler.instance()
                );
    }
}
