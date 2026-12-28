package dev.orderflow.application.port;

import java.util.List;
import java.util.UUID;

/** The relay's view of the outbox. */
public interface PendingEvents {
    record PendingEvent(UUID eventId, UUID orderId, String payload) {
    }

    /** Locks up to {@code limit} unpublished events that no other relay holds. */
    List<PendingEvent> lockBatch(int limit);

    void markPublished(UUID eventId);

    void markFailed(UUID eventId);
}
