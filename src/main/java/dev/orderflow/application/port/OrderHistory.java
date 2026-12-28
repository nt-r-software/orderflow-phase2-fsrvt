package dev.orderflow.application.port;

import dev.orderflow.domain.Order;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Reading orders. */
public interface OrderHistory {
    Optional<Order> find(UUID id);

    List<Order> recent(int limit);
}
