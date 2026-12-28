package dev.orderflow.adapter.out.persistence;

import dev.orderflow.application.port.StockLevels;
import dev.orderflow.application.port.StockReservation;
import dev.orderflow.domain.Quantity;
import dev.orderflow.domain.Sku;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
class JdbcInventory implements StockReservation, StockLevels {
    private final JdbcClient jdbc;

    JdbcInventory(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<Sku, Integer> availability() {
        return jdbc.sql("SELECT sku, available FROM stock")
                .query((rs, n) -> Map.entry(new Sku(rs.getString(1)), rs.getInt(2)))
                .list().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    // snippet:reserve
    /** MANDATORY: a reservation never commits without its order. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean reserve(Sku sku, Quantity quantity) {
        // Check and decrement in ONE statement. PostgreSQL row-locks the stock row and
        // re-evaluates the WHERE clause after a concurrent writer commits.
        return jdbc.sql("UPDATE stock SET available = available - :q WHERE sku = :sku AND available >= :q")
                .param("q", quantity.value())
                .param("sku", sku.value())
                .update() == 1;
    }
    // end-snippet
}
