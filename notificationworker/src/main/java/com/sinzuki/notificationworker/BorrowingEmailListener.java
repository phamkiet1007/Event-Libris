package com.sinzuki.notificationworker;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import static com.sinzuki.notificationworker.EmailDeliveryLedger.Status.READY;
import static com.sinzuki.notificationworker.EmailDeliveryLedger.Status.SENDING;
import static com.sinzuki.notificationworker.EmailDeliveryLedger.Status.SENT;
import static com.sinzuki.notificationworker.EmailDeliveryLedger.Status.SKIPPED;

@Component
class BorrowingEmailListener {
    private final ObjectMapper mapper;
    private final EmailDeliveryLedger ledger;
    private final NotificationRecipientClient recipients;
    private final BorrowingMail mail;

    BorrowingEmailListener(ObjectMapper mapper, EmailDeliveryLedger ledger,
            NotificationRecipientClient recipients, BorrowingMail mail) {
        this.mapper = mapper;
        this.ledger = ledger;
        this.recipients = recipients;
        this.mail = mail;
    }

    @KafkaListener(topics = {BorrowingEmailEvent.BORROWED_TOPIC, BorrowingEmailEvent.RETURNED_TOPIC})
    void onRecord(ConsumerRecord<String, String> record) {
        BorrowingEmailEvent event = BorrowingEmailEvent.read(mapper, record);
        String id = event.eventId();
        ledger.register(id);
        switch (ledger.status(id)) {
            case SENT, SKIPPED, FAILED -> { return; }
            case SENDING -> throw new PermanentDeliveryFailure("Previous SMTP attempt has an unconfirmed outcome");
            case READY -> { }
        }

        var recipient = recipients.find(event);
        if (recipient.isEmpty()) {
            ledger.transition(id, READY, SKIPPED);
            return;
        }
        var message = mail.prepare(event, recipient.get());
        if (!ledger.claim(id)) {
            throw new RetryableDeliveryFailure("Delivery is already being processed");
        }
        try {
            mail.send(message);
        } catch (RetryableDeliveryFailure failure) {
            ledger.transition(id, SENDING, READY);
            throw failure;
        }
        ledger.transition(id, SENDING, SENT);
    }
}
