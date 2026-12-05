package com.sinzuki.notificationworker;

final class RetryableDeliveryFailure extends RuntimeException {
    RetryableDeliveryFailure(String reason) {
        super(reason);
    }
}
