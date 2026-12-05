package com.sinzuki.notificationworker;

final class PermanentDeliveryFailure extends RuntimeException {
    PermanentDeliveryFailure(String reason) {
        super(reason);
    }
}
