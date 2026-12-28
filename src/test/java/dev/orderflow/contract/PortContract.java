package dev.orderflow.contract;

import static org.assertj.core.api.Assertions.assertThat;

import dev.orderflow.application.port.OrderStore;
import dev.orderflow.application.port.StockReservation;
import dev.orderflow.application.port.UnitOfWork;
import dev.orderflow.domain.CustomerName;
import dev.orderflow.domain.IdempotencyKey;
import dev.orderflow.domain.Money;
import dev.orderflow.domain.Order;
import dev.orderflow.domain.OrderLine;
import dev.orderflow.domain.Quantity;
import dev.orderflow.domain.Sku;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** What every implementation of the order ports must do: run against the fake AND PostgreSQL. */
public abstract class PortContract {

    protected static final Sku SKU = new Sku("CAP-CLAY-U");

    protected abstract UnitOfWork unitOfWork();

    protected abstract StockReservation stock();

    protected abstract OrderStore orders();

    /** Sets how many units of {@link #SKU} are available. */
    protected abstract void stockIs(int units);

    private boolean reserve(int units) {
        return unitOfWork().execute(() -> stock().reserve(SKU, new Quantity(units)));
    }

    private static Order order() {
        return new Order(UUID.randomUUID(), new CustomerName("Ada"), Instant.EPOCH,
                List.of(new OrderLine(SKU, new Quantity(1), new Money(1500))));
    }

    @Test
    void reservesAllOfTheRequestedUnitsOrNone() {
        stockIs(3);

        assertThat(reserve(4)).isFalse();
        assertThat(reserve(3)).isTrue();
        assertThat(reserve(1)).isFalse();
    }

    @Test
    void theFirstClaimOfAKeyWins() {
        var key = new IdempotencyKey(UUID.randomUUID().toString());
        var first = order();

        assertThat((boolean) unitOfWork().execute(() -> orders().claim(key, "one", first))).isTrue();
        assertThat((boolean) unitOfWork().execute(() -> orders().claim(key, "two", order()))).isFalse();
        assertThat(orders().claimOf(key)).contains(new OrderStore.Claim(first.id(), "one"));
    }
}
