package dev.orderflow.application;

import dev.orderflow.application.port.EventOutbox;
import dev.orderflow.application.port.OrderHistory;
import dev.orderflow.application.port.OrderStore;
import dev.orderflow.application.port.ProductCatalog;
import dev.orderflow.application.port.StockReservation;
import dev.orderflow.application.port.UnitOfWork;
import dev.orderflow.domain.Cart;
import dev.orderflow.domain.IdempotencyKey;
import dev.orderflow.domain.Order;
import dev.orderflow.domain.OrderException;
import dev.orderflow.domain.OrderLine;
import dev.orderflow.domain.OrderPlaced;
import dev.orderflow.domain.Product;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/** Use case: place an order exactly once per idempotency key. */
public class PlaceOrder {

    /** {@code replayed} is true when the key had already produced this order. */
    public record Placement(Order order, boolean replayed) {
    }

    private final UnitOfWork unitOfWork;
    private final ProductCatalog catalog;
    private final StockReservation stock;
    private final OrderStore orders;
    private final OrderHistory history;
    private final EventOutbox outbox;
    private final Clock clock;

    public PlaceOrder(UnitOfWork unitOfWork, ProductCatalog catalog, StockReservation stock,
            OrderStore orders, OrderHistory history, EventOutbox outbox, Clock clock) {
        this.unitOfWork = unitOfWork;
        this.catalog = catalog;
        this.stock = stock;
        this.orders = orders;
        this.history = history;
        this.outbox = outbox;
        this.clock = clock;
    }

    // snippet:place
    public Placement place(IdempotencyKey key, Cart cart) {
        String fingerprint = cart.fingerprint();
        return unitOfWork.execute(() -> {
            Order order = Order.place(UUID.randomUUID(), clock.instant().truncatedTo(ChronoUnit.MICROS), cart,
                    sku -> catalog.find(sku).map(Product::price)
                            .orElseThrow(() -> OrderException.unknownProduct(sku)));

            // 1. Claim the key. A concurrent request with the same key waits for us to commit
            //    (then claims nothing) or to roll back (then proceeds).
            if (!orders.claim(key, fingerprint, order)) {
                return replay(key, fingerprint);
            }

            // 2. Reserve stock. One failing line rolls back everything, including the key.
            for (OrderLine line : order.lines()) {
                if (!stock.reserve(line.sku(), line.quantity())) {
                    throw OrderException.outOfStock(line.sku());
                }
            }
            orders.saveLines(order);

            // 3. Record the event in the same unit of work. No broker is called here.
            outbox.append(new OrderPlaced(UUID.randomUUID(), clock.instant(), order));
            return new Placement(order, false);
        });
    }
    // end-snippet

    private Placement replay(IdempotencyKey key, String fingerprint) {
        OrderStore.Claim claim = orders.claimOf(key).orElseThrow();
        if (!claim.fingerprint().equals(fingerprint)) {
            throw OrderException.keyReused();
        }
        return new Placement(history.find(claim.orderId()).orElseThrow(OrderException::notFound), true);
    }
}
