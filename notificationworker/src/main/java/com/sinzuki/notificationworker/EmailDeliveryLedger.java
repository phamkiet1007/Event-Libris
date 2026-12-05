package com.sinzuki.notificationworker;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class EmailDeliveryLedger {
    enum Status { READY, SENDING, SENT, SKIPPED, FAILED }

    private final JdbcClient jdbc;

    EmailDeliveryLedger(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void register(String eventId) {
        jdbc.sql("""
                INSERT INTO notifications.email_deliveries (event_id, status)
                VALUES (:id, 'READY') ON CONFLICT DO NOTHING
                """).param("id", eventId).update();
    }

    Status status(String eventId) {
        return jdbc.sql("SELECT status FROM notifications.email_deliveries WHERE event_id = :id")
                .param("id", eventId).query(Status.class).single();
    }

    boolean claim(String eventId) {
        return jdbc.sql("""
                UPDATE notifications.email_deliveries
                SET status = 'SENDING', attempts = attempts + 1, updated_at = CURRENT_TIMESTAMP
                WHERE event_id = :id AND status = 'READY'
                """).param("id", eventId).update() == 1;
    }

    void transition(String eventId, Status from, Status to) {
        jdbc.sql("""
                UPDATE notifications.email_deliveries
                SET status = :next, updated_at = CURRENT_TIMESTAMP
                WHERE event_id = :id AND status = :current
                """).param("id", eventId).param("current", from.name()).param("next", to.name()).update();
    }

    void fail(String eventId) {
        jdbc.sql("""
                UPDATE notifications.email_deliveries
                SET status = 'FAILED', updated_at = CURRENT_TIMESTAMP
                WHERE event_id = :id AND status IN ('READY', 'SENDING')
                """).param("id", eventId).update();
    }
}
