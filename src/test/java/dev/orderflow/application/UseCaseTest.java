package dev.orderflow.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.orderflow.application.port.EventPublisher.Outcome;
import dev.orderflow.application.port.PendingEvents.PendingEvent;
import dev.orderflow.domain.Cart;
import dev.orderflow.domain.CustomerName;
import dev.orderflow.domain.IdempotencyKey;
import dev.orderflow.domain.Money;
import dev.orderflow.domain.OrderException;
import dev.orderflow.domain.Quantity;
import dev.orderflow.domain.Sku;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Use cases with no Spring, database or broker. */
class UseCaseTest {

    private final InMemoryShop shop = new InMemoryShop().product("TEE", 1800, 5).product("CAP", 1500, 1);
    private final PlaceOrder placeOrder =
            new PlaceOrder(shop, shop, shop, shop, shop, shop, Clock.systemUTC());
    private final IdempotencyKey key = new IdempotencyKey("key-0001");

    private static Cart cart(String... skuAndQuantity) {
        var items = Stream.of(skuAndQuantity).map(s -> s.split(":"))
                .map(p -> new Cart.Item(new Sku(p[0]), new Quantity(Integer.parseInt(p[1]))))
                .toList();
        return Cart.of(new CustomerName("Ada"), items);
    }

    @Test
    void placesAnOrderAndRecordsOneEvent() {
        var placement = placeOrder.place(key, cart("TEE:2"));

        assertThat(placement.replayed()).isFalse();
        assertThat(placement.order().total()).isEqualTo(new Money(3600));
        assertThat(shop.stock).containsEntry(new Sku("TEE"), 3);
        assertThat(shop.events).extracting(e -> e.order().id()).containsExactly(placement.order().id());
    }

    @Test
    void aRetryReturnsTheFirstOrderWithoutReservingAgain() {
        var first = placeOrder.place(key, cart("TEE:1"));
        var again = placeOrder.place(key, cart("TEE:1"));

        assertThat(again.replayed()).isTrue();
        assertThat(again.order().id()).isEqualTo(first.order().id());
        assertThat(shop.stock).containsEntry(new Sku("TEE"), 4);
        assertThat(shop.events).hasSize(1);
    }

    @Test
    void reusingAKeyForSomethingElseIsRejected() {
        placeOrder.place(key, cart("TEE:1"));

        assertThatThrownBy(() -> placeOrder.place(key, cart("TEE:2")))
                .isInstanceOfSatisfying(OrderException.class,
                        e -> assertThat(e.reason()).isEqualTo(OrderException.Reason.KEY_REUSED));
    }

    @Test
    void oneShortLineRollsBackStockAndFreesTheKey() {
        assertThatThrownBy(() -> placeOrder.place(key, cart("CAP:1", "TEE:6")))
                .hasMessage("Not enough stock for TEE");

        assertThat(shop.stock).containsEntry(new Sku("CAP"), 1).containsEntry(new Sku("TEE"), 5);
        assertThat(shop.events).isEmpty();
        assertThat(placeOrder.place(key, cart("TEE:1")).replayed()).isFalse();
    }

    @Test
    void anUnknownProductIsRejectedBeforeTheKeyIsClaimed() {
        assertThatThrownBy(() -> placeOrder.place(key, cart("NOPE:1"))).hasMessage("Unknown product NOPE");
        assertThat(shop.claimOf(key)).isEmpty();
    }

    private PendingEvent pendingEvent() {
        var event = new PendingEvent(UUID.randomUUID(), UUID.randomUUID(), "{}");
        shop.pending.add(event);
        return event;
    }

    @Test
    void theRelayStopsAtTheFirstFailureAndCountsTheAttempt() {
        var first = pendingEvent();
        var second = pendingEvent();
        var third = pendingEvent();
        List<UUID> tried = new ArrayList<>();
        var relay = new RelayOutbox(shop, shop, event -> {
            tried.add(event.eventId());
            return event.equals(second) ? Outcome.FAILED : Outcome.SENT;
        });

        assertThat(relay.publishPending()).isEqualTo(1);
        assertThat(tried).containsExactly(first.eventId(), second.eventId());
        assertThat(shop.published).containsExactly(first.eventId());
        assertThat(shop.failed).containsExactly(second.eventId()).doesNotContain(third.eventId());
    }

    @Test
    void anInterruptedRelayDoesNotBlameTheEvent() {
        pendingEvent();
        var relay = new RelayOutbox(shop, shop, event -> Outcome.INTERRUPTED);

        assertThat(relay.publishPending()).isZero();
        assertThat(shop.failed).isEmpty();
    }

    @Test
    void aRedeliveredEventProducesOnePickingTicket() {
        var fulfil = new FulfilOrder(shop, shop);
        UUID event = UUID.randomUUID();

        assertThat(fulfil.handle(event, UUID.randomUUID())).isTrue();
        assertThat(fulfil.handle(event, UUID.randomUUID())).isFalse();
        assertThat(shop.tickets).hasSize(1);
    }
}
