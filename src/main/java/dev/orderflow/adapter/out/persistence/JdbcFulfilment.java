package dev.orderflow.adapter.out.persistence;

import dev.orderflow.application.model.Pipeline;
import dev.orderflow.application.port.FulfilmentLog;
import dev.orderflow.application.port.PipelineStats;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcFulfilment implements FulfilmentLog, PipelineStats {
    private final JdbcClient jdbc;

    JdbcFulfilment(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean markProcessed(UUID eventId) {
        return jdbc.sql("INSERT INTO processed_event (event_id) VALUES (?) ON CONFLICT DO NOTHING")
                .param(eventId).update() == 1;
    }

    @Override
    public void createPickingTicket(UUID eventId, UUID orderId) {
        jdbc.sql("INSERT INTO picking_ticket (event_id, order_id) VALUES (?, ?)").params(eventId, orderId).update();
    }

    @Override
    public Pipeline current() {
        return jdbc.sql("""
                SELECT (SELECT count(*) FROM outbox WHERE published_at IS NULL),
                       (SELECT count(*) FROM outbox WHERE published_at IS NOT NULL),
                       (SELECT count(*) FROM picking_ticket)""")
                .query((rs, n) -> new Pipeline(rs.getInt(1), rs.getInt(2), rs.getInt(3)))
                .single();
    }
}
