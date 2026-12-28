package dev.orderflow.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.orderflow.adapter.contract.OrderPlacedMessage;
import dev.orderflow.adapter.in.messaging.OrderPlacedListener;
import dev.orderflow.application.FulfilOrder;
import dev.orderflow.domain.CustomerName;
import dev.orderflow.domain.Money;
import dev.orderflow.domain.Order;
import dev.orderflow.domain.OrderLine;
import dev.orderflow.domain.OrderPlaced;
import dev.orderflow.domain.Quantity;
import dev.orderflow.domain.Sku;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Producer and consumer are both checked against one file, the v1 event contract. */
class OrderPlacedContractTest {

    private static final UUID EVENT = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID ORDER = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private final JsonMapper json = JsonMapper.builder().build();

    private String golden() throws IOException {
        try (var in = getClass().getResourceAsStream("/contracts/order-placed.v1.json")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void producerWritesExactlyTheContract() throws IOException {
        var order = new Order(ORDER, new CustomerName("Ada"), Instant.EPOCH,
                List.of(new OrderLine(new Sku("TEE-SAND-M"), new Quantity(2), new Money(1800))));
        var message = OrderPlacedMessage.from(new OrderPlaced(EVENT, Instant.parse("2026-01-01T00:00:00Z"), order));

        assertThat(json.readTree(json.writeValueAsString(message))).isEqualTo(json.readTree(golden()));
    }

    @Test
    void consumerUnderstandsTheContractAndToleratesNewFields() throws Exception {
        var fulfil = mock(FulfilOrder.class);
        var constructor = OrderPlacedListener.class.getDeclaredConstructor(FulfilOrder.class, JsonMapper.class);
        constructor.setAccessible(true);
        var listener = constructor.newInstance(fulfil, json);

        listener.on(golden().replaceFirst("\\{", "{\"addedLater\": true,"));

        verify(fulfil).handle(EVENT, ORDER);
    }
}
