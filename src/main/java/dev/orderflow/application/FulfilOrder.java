package dev.orderflow.application;

import dev.orderflow.application.port.FulfilmentLog;
import dev.orderflow.application.port.UnitOfWork;
import java.util.UUID;

/** Use case: stands in for a warehouse by writing one fake picking ticket per order event. */
public class FulfilOrder {

    private final UnitOfWork unitOfWork;
    private final FulfilmentLog log;

    public FulfilOrder(UnitOfWork unitOfWork, FulfilmentLog log) {
        this.unitOfWork = unitOfWork;
        this.log = log;
    }

    // snippet:fulfil
    /** The dedup marker and the side effect commit together, so a redelivery does nothing. */
    public boolean handle(UUID eventId, UUID orderId) {
        return unitOfWork.execute(() -> {
            if (!log.markProcessed(eventId)) {
                return false;
            }
            log.createPickingTicket(eventId, orderId);
            return true;
        });
    }
    // end-snippet
}
