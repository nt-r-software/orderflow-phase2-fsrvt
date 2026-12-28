package dev.orderflow.adapter.in.messaging;

import dev.orderflow.adapter.contract.OrderPlacedMessage;
import dev.orderflow.application.FulfilOrder;
import java.util.UUID;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class OrderPlacedListener {

    private final FulfilOrder fulfilOrder;
    private final JsonMapper json;

    OrderPlacedListener(FulfilOrder fulfilOrder, JsonMapper json) {
        this.fulfilOrder = fulfilOrder;
        this.json = json;
    }

    // snippet:listen
    /** Tolerant reader: requires only the two fields it uses, so the producer can add more. */
    @KafkaListener(topics = OrderPlacedMessage.TOPIC, groupId = "fulfilment")
    public void on(String payload) {
        JsonNode event = json.readTree(payload);
        fulfilOrder.handle(UUID.fromString(event.required("eventId").asString()),
                UUID.fromString(event.required("orderId").asString()));
    }
    // end-snippet
}
