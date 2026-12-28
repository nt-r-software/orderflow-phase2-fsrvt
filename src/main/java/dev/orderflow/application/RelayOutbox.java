package dev.orderflow.application;

import dev.orderflow.application.port.EventPublisher;
import dev.orderflow.application.port.PendingEvents;
import dev.orderflow.application.port.UnitOfWork;

/** Use case: move committed events to the broker, at least once. */
public class RelayOutbox {

    private final UnitOfWork unitOfWork;
    private final PendingEvents pending;
    private final EventPublisher publisher;

    public RelayOutbox(UnitOfWork unitOfWork, PendingEvents pending, EventPublisher publisher) {
        this.unitOfWork = unitOfWork;
        this.pending = pending;
        this.publisher = publisher;
    }

    // snippet:relay
    /** A crash between the broker ack and the commit republishes the event. */
    public int publishPending() {
        return unitOfWork.execute(() -> {
            int sent = 0;
            for (var event : pending.lockBatch(20)) {
                var outcome = publisher.publish(event);
                if (outcome == EventPublisher.Outcome.SENT) {
                    pending.markPublished(event.eventId());
                    sent++;
                    continue;
                }
                if (outcome == EventPublisher.Outcome.FAILED) {
                    pending.markFailed(event.eventId());
                }
                break; // the broker is probably down: try again on the next tick
            }
            return sent;
        });
    }
    // end-snippet
}
