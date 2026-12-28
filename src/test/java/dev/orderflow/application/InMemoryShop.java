package dev.orderflow.application;

import dev.orderflow.application.port.EventOutbox;
import dev.orderflow.application.port.FulfilmentLog;
import dev.orderflow.application.port.OrderHistory;
import dev.orderflow.application.port.OrderStore;
import dev.orderflow.application.port.PendingEvents;
import dev.orderflow.application.port.ProductCatalog;
import dev.orderflow.application.port.StockReservation;
import dev.orderflow.application.port.UnitOfWork;
import dev.orderflow.domain.IdempotencyKey;
import dev.orderflow.domain.Money;
import dev.orderflow.domain.Order;
import dev.orderflow.domain.OrderPlaced;
import dev.orderflow.domain.Product;
import dev.orderflow.domain.Quantity;
import dev.orderflow.domain.Sku;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/** Fake adapters, small enough to read. The port contract tests keep them honest against JDBC. */
public class InMemoryShop implements UnitOfWork, ProductCatalog, StockReservation, OrderStore, OrderHistory,
        EventOutbox, FulfilmentLog, PendingEvents {

    public final Map<Sku, Integer> stock = new HashMap<>();
    public final Map<UUID, Order> orders = new LinkedHashMap<>();
    public final List<OrderPlaced> events = new ArrayList<>();
    public final List<PendingEvent> pending = new ArrayList<>();
    public final List<UUID> published = new ArrayList<>();
    public final List<UUID> failed = new ArrayList<>();
    public final List<UUID> tickets = new ArrayList<>();
    private final Map<Sku, Product> products = new LinkedHashMap<>();
    private final Map<IdempotencyKey, Claim> claims = new HashMap<>();
    private final Set<UUID> processed = new HashSet<>();

    public InMemoryShop product(String sku, int priceCents, int available) {
        var id = new Sku(sku);
        products.put(id, new Product(id, sku, "c", "s", new Money(priceCents)));
        stock.put(id, available);
        return this;
    }

    /** Restores the previous state when the work throws, like a database rollback. */
    @Override
    public <T> T execute(Supplier<T> work) {
        var stockBefore = new HashMap<>(stock);
        var claimsBefore = new HashMap<>(claims);
        var ordersBefore = new LinkedHashMap<>(orders);
        int eventsBefore = events.size();
        try {
            return work.get();
        } catch (RuntimeException e) {
            stock.clear();
            stock.putAll(stockBefore);
            claims.clear();
            claims.putAll(claimsBefore);
            orders.clear();
            orders.putAll(ordersBefore);
            events.subList(eventsBefore, events.size()).clear();
            throw e;
        }
    }

    @Override
    public List<Product> all() {
        return List.copyOf(products.values());
    }

    @Override
    public Optional<Product> find(Sku sku) {
        return Optional.ofNullable(products.get(sku));
    }

    @Override
    public boolean reserve(Sku sku, Quantity quantity) {
        int available = stock.getOrDefault(sku, 0);
        if (available < quantity.value()) {
            return false;
        }
        stock.put(sku, available - quantity.value());
        return true;
    }

    @Override
    public boolean claim(IdempotencyKey key, String fingerprint, Order order) {
        if (claims.putIfAbsent(key, new Claim(order.id(), fingerprint)) != null) {
            return false;
        }
        orders.put(order.id(), order);
        return true;
    }

    @Override
    public Optional<Claim> claimOf(IdempotencyKey key) {
        return Optional.ofNullable(claims.get(key));
    }

    @Override
    public void saveLines(Order order) {
        orders.put(order.id(), order);
    }

    @Override
    public Optional<Order> find(UUID id) {
        return Optional.ofNullable(orders.get(id));
    }

    @Override
    public List<Order> recent(int limit) {
        return orders.values().stream().limit(limit).toList();
    }

    @Override
    public void append(OrderPlaced event) {
        events.add(event);
    }

    @Override
    public boolean markProcessed(UUID eventId) {
        return processed.add(eventId);
    }

    @Override
    public void createPickingTicket(UUID eventId, UUID orderId) {
        tickets.add(orderId);
    }

    @Override
    public List<PendingEvent> lockBatch(int limit) {
        return pending.stream().filter(e -> !published.contains(e.eventId())).limit(limit).toList();
    }

    @Override
    public void markPublished(UUID eventId) {
        published.add(eventId);
    }

    @Override
    public void markFailed(UUID eventId) {
        failed.add(eventId);
    }
}
