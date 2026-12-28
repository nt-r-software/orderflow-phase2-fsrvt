package dev.orderflow.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DomainTest {

    private static Cart.Item item(String sku, int quantity) {
        return new Cart.Item(new Sku(sku), new Quantity(quantity));
    }

    private static Cart cart(String name, Cart.Item... items) {
        return Cart.of(new CustomerName(name), List.of(items));
    }

    @Test
    void mergesRepeatedSkusInAStableLockOrder() {
        var cart = cart("Ada", item("B", 1), item("A", 2), item("B", 3));

        assertThat(cart.items().keySet()).extracting(Sku::value).containsExactly("A", "B");
        assertThat(cart.items().values()).extracting(Quantity::value).containsExactly(2, 4);
    }

    @Test
    void appliesThePerSkuLimitAfterMerging() {
        assertThatThrownBy(() -> cart("Ada", item("A", 6), item("A", 5)))
                .isInstanceOf(OrderException.class)
                .hasMessage("At most 10 units of A per order");
    }

    @Test
    void fingerprintIgnoresLineOrderAndPaddingButNotContent() {
        var one = cart("Ada", item("A", 1), item("B", 1));
        var reordered = cart(" Ada ", item("B", 1), item("A", 1));
        var other = cart("Ada", item("A", 2), item("B", 1));

        assertThat(one.fingerprint()).isEqualTo(reordered.fingerprint()).isNotEqualTo(other.fingerprint());
    }

    /** Pinned: changing the format would turn every stored retry into "key reused". Same value as Phase 1. */
    @Test
    void fingerprintFormatIsStable() {
        // sha256("3:Ada{A=1, B=2}")
        assertThat(cart("Ada", item("A", 1), item("B", 2)).fingerprint())
                .isEqualTo("7e3b8a557d114416daa0c239b0880ea5c98eb2753fb3b8d1785c5be386341771");
    }

    @Test
    void orderPricesLinesFromTheCatalogueAndDerivesItsTotal() {
        var order = Order.place(UUID.randomUUID(), Instant.EPOCH, cart("Ada", item("A", 2), item("B", 1)),
                sku -> new Money(sku.value().equals("A") ? 500 : 125));

        assertThat(order.total()).isEqualTo(new Money(1125));
    }

    @Test
    void valueObjectsRefuseInvalidStates() {
        assertThatThrownBy(() -> new Quantity(0)).isInstanceOf(OrderException.class);
        assertThatThrownBy(() -> new Quantity(11)).isInstanceOf(OrderException.class);
        assertThatThrownBy(() -> new Sku(" ")).isInstanceOf(OrderException.class);
        assertThatThrownBy(() -> new CustomerName("   ")).isInstanceOf(OrderException.class);
        assertThatThrownBy(() -> new IdempotencyKey("short")).isInstanceOf(OrderException.class);
        assertThatThrownBy(() -> new Money(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Money(Integer.MAX_VALUE).plus(new Money(1)))
                .isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(() -> Cart.of(new CustomerName("Ada"), List.of())).isInstanceOf(OrderException.class);
    }

    @Test
    void anOrderCannotHaveTwoLinesForOneSku() {
        var line = new OrderLine(new Sku("A"), new Quantity(1), new Money(1));

        assertThatThrownBy(() -> new Order(UUID.randomUUID(), new CustomerName("Ada"), Instant.EPOCH,
                List.of(line, line))).isInstanceOf(OrderException.class);
    }
}
