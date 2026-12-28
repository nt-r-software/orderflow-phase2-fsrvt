package dev.orderflow.application.port;

import dev.orderflow.domain.IdempotencyKey;
import dev.orderflow.domain.Order;
import java.util.Optional;
import java.util.UUID;

/** Writing orders. Calls must happen inside one {@link UnitOfWork}. */
public interface OrderStore {
    record Claim(UUID orderId, String fingerprint) {
    }

    /** Binds the key to this order. False if the key is already bound; nothing is written then. */
    boolean claim(IdempotencyKey key, String fingerprint, Order order);

    Optional<Claim> claimOf(IdempotencyKey key);

    void saveLines(Order order);
}
