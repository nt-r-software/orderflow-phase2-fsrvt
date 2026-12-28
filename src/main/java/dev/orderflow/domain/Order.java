package dev.orderflow.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

/** A placed order. Its total is derived from its lines, so the two cannot disagree. */
public record Order(UUID id, CustomerName customer, Instant createdAt, List<OrderLine> lines) {

    public Order {
        Objects.requireNonNull(id);
        Objects.requireNonNull(customer);
        Objects.requireNonNull(createdAt);
        lines = List.copyOf(lines);
        if (lines.isEmpty()) {
            throw OrderException.invalid("An order needs at least one line");
        }
        if (lines.stream().map(OrderLine::sku).distinct().count() != lines.size()) {
            throw OrderException.invalid("An order has one line per SKU");
        }
    }

    // snippet:place
    /** Prices come from the catalogue, never from the client. */
    public static Order place(UUID id, Instant now, Cart cart, Function<Sku, Money> priceOf) {
        List<OrderLine> lines = cart.items().entrySet().stream()
                .map(item -> new OrderLine(item.getKey(), item.getValue(), priceOf.apply(item.getKey())))
                .toList();
        return new Order(id, cart.customer(), now, lines);
    }
    // end-snippet

    public Money total() {
        return lines.stream().map(OrderLine::total).reduce(Money.ZERO, Money::plus);
    }
}
