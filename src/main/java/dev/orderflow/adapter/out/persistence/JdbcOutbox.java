package dev.orderflow.adapter.out.persistence;

import dev.orderflow.adapter.contract.OrderPlacedMessage;
import dev.orderflow.application.port.EventOutbox;
import dev.orderflow.application.port.PendingEvents;
import dev.orderflow.domain.OrderPlaced;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Repository
class JdbcOutbox implements EventOutbox, PendingEvents {
    private final JdbcClient jdbc;
    private final JsonMapper json;

    JdbcOutbox(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /** MANDATORY: refuses to run outside the business transaction it must be atomic with. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void append(OrderPlaced event) {
        jdbc.sql("INSERT INTO outbox (event_id, order_id, payload) VALUES (?, ?, ?)")
                .params(event.eventId(), event.order().id(),
                        json.writeValueAsString(OrderPlacedMessage.from(event)))
                .update();
    }

    // snippet:lock
    /**
     * SKIP LOCKED lets a second instance take other rows instead of waiting or double-sending.
     * Fewest attempts first, so one failing event cannot block the ones behind it.
     */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public List<PendingEvent> lockBatch(int limit) {
        return jdbc.sql("""
                SELECT event_id, order_id, payload FROM outbox WHERE published_at IS NULL
                ORDER BY attempts, created_at LIMIT ? FOR UPDATE SKIP LOCKED""")
                .param(limit)
                .query(PendingEvent.class).list();
    }
    // end-snippet

    @Override
    public void markPublished(UUID eventId) {
        jdbc.sql("UPDATE outbox SET published_at = now(), attempts = attempts + 1 WHERE event_id = ?")
                .param(eventId).update();
    }

    @Override
    public void markFailed(UUID eventId) {
        jdbc.sql("UPDATE outbox SET attempts = attempts + 1 WHERE event_id = ?").param(eventId).update();
    }
}
