package dev.orderflow.adapter.out.messaging;

import dev.orderflow.adapter.contract.OrderPlacedMessage;
import dev.orderflow.application.port.EventPublisher;
import dev.orderflow.application.port.PendingEvents.PendingEvent;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.stereotype.Component;

@Component
class KafkaEventPublisher implements EventPublisher {
    private static final Logger log = LoggerFactory.getLogger(KafkaEventPublisher.class);

    private final KafkaOperations<String, String> kafka;

    KafkaEventPublisher(KafkaOperations<String, String> kafka) {
        this.kafka = kafka;
    }

    /** Keyed by order id. Returns only after the broker acknowledged, or gave up. */
    @Override
    public Outcome publish(PendingEvent event) {
        try {
            kafka.send(OrderPlacedMessage.TOPIC, event.orderId().toString(), event.payload())
                    .get(10, TimeUnit.SECONDS);
            return Outcome.SENT;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Outcome.INTERRUPTED;
        } catch (ExecutionException | TimeoutException | RuntimeException e) {
            log.warn("Publishing event {} failed; it stays in the outbox", event.eventId(), e);
            return Outcome.FAILED;
        }
    }
}
