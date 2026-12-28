package dev.orderflow.adapter.contract;

import dev.orderflow.domain.OrderPlaced;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Wire format of the {@value #TOPIC} topic, the contract between producer and consumer.
 * It is deliberately separate from the domain event, so the domain can change without breaking it.
 */
public record OrderPlacedMessage(UUID eventId, String type, int version, Instant occurredAt,
                                 UUID orderId, int totalCents, List<Line> lines) {

    public static final String TOPIC = "orderflow.order-placed.v1";

    public record Line(String sku, int quantity, int unitPriceCents) {
    }

    public static OrderPlacedMessage from(OrderPlaced event) {
        var order = event.order();
        return new OrderPlacedMessage(event.eventId(), "OrderPlaced", 1, event.occurredAt(), order.id(),
                order.total().cents(),
                order.lines().stream()
                        .map(l -> new Line(l.sku().value(), l.quantity().value(), l.unitPrice().cents()))
                        .toList());
    }
}
