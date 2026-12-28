package dev.orderflow.application.port;

public interface EventPublisher {
    enum Outcome { SENT, FAILED, INTERRUPTED }

    Outcome publish(PendingEvents.PendingEvent event);
}
