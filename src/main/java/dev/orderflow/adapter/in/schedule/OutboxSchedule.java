package dev.orderflow.adapter.in.schedule;

import dev.orderflow.application.RelayOutbox;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** A timer is just another way into the application; tests switch it off and call the use case. */
@Component
@ConditionalOnProperty(name = "orderflow.outbox.scheduled", havingValue = "true", matchIfMissing = true)
class OutboxSchedule {

    private final RelayOutbox relay;

    OutboxSchedule(RelayOutbox relay) {
        this.relay = relay;
    }

    @Scheduled(fixedDelayString = "${orderflow.outbox.delay:1s}")
    void tick() {
        relay.publishPending();
    }
}
