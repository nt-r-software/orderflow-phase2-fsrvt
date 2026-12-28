package dev.orderflow.adapter.out.persistence;

import dev.orderflow.application.port.OrderHistory;
import dev.orderflow.application.port.OrderStore;
import dev.orderflow.domain.CustomerName;
import dev.orderflow.domain.IdempotencyKey;
import dev.orderflow.domain.Money;
import dev.orderflow.domain.Order;
import dev.orderflow.domain.OrderLine;
import dev.orderflow.domain.Quantity;
import dev.orderflow.domain.Sku;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
class JdbcOrders implements OrderStore, OrderHistory {
    private final JdbcClient jdbc;

    JdbcOrders(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    // snippet:claim
    /** The unique index, not application code, decides who wins a race for a key. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean claim(IdempotencyKey key, String fingerprint, Order order) {
        return jdbc.sql("""
                INSERT INTO orders (id, idempotency_key, request_hash, customer_name, total_cents, created_at)
                VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT (idempotency_key) DO NOTHING""")
                .params(order.id(), key.value(), fingerprint, order.customer().value(),
                        order.total().cents(), Timestamp.from(order.createdAt()))
                .update() == 1;
    }
    // end-snippet

    @Override
    public Optional<Claim> claimOf(IdempotencyKey key) {
        return jdbc.sql("SELECT id, request_hash FROM orders WHERE idempotency_key = ?")
                .param(key.value())
                .query((rs, n) -> new Claim(rs.getObject(1, UUID.class), rs.getString(2)))
                .optional();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void saveLines(Order order) {
        for (OrderLine line : order.lines()) {
            jdbc.sql("INSERT INTO order_line (order_id, sku, quantity, unit_price_cents) VALUES (?, ?, ?, ?)")
                    .params(order.id(), line.sku().value(), line.quantity().value(), line.unitPrice().cents())
                    .update();
        }
    }

    @Override
    public Optional<Order> find(UUID id) {
        List<OrderLine> lines = jdbc
                .sql("SELECT sku, quantity, unit_price_cents FROM order_line WHERE order_id = ? ORDER BY sku")
                .param(id)
                .query((rs, n) -> new OrderLine(new Sku(rs.getString(1)), new Quantity(rs.getInt(2)),
                        new Money(rs.getInt(3))))
                .list();
        return jdbc.sql("SELECT customer_name, created_at FROM orders WHERE id = ?")
                .param(id)
                .query((rs, n) -> new Order(id, new CustomerName(rs.getString(1)),
                        rs.getTimestamp(2).toInstant(), lines))
                .optional();
    }

    @Override
    public List<Order> recent(int limit) {
        return jdbc.sql("SELECT id FROM orders ORDER BY created_at DESC LIMIT ?")
                .param(limit)
                .query(UUID.class).list().stream()
                .map(id -> find(id).orElseThrow())
                .toList();
    }
}
