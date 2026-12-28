package dev.orderflow.application.model;

/** How far placed orders have travelled: outbox, broker, consumer. */
public record Pipeline(int outboxPending, int outboxPublished, int pickingTickets) {
}
