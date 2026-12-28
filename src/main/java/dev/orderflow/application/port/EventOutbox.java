package dev.orderflow.application.port;

import dev.orderflow.domain.OrderPlaced;

public interface EventOutbox {
    /** Records the event in the current unit of work, so it commits with the order or not at all. */
    void append(OrderPlaced event);
}
