package dev.orderflow.application.port;

import java.util.UUID;

/** Owned by the fulfilment consumer. */
public interface FulfilmentLog {
    /** False if this event was already processed. */
    boolean markProcessed(UUID eventId);

    void createPickingTicket(UUID eventId, UUID orderId);
}
