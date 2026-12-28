package dev.orderflow.domain;

import java.time.Instant;
import java.util.UUID;

/** Domain event. How it is serialised is an adapter concern. */
public record OrderPlaced(UUID eventId, Instant occurredAt, Order order) {
}
