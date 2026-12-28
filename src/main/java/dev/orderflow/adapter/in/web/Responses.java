package dev.orderflow.adapter.in.web;

import dev.orderflow.application.ShopQueries;
import dev.orderflow.domain.Order;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The public JSON contract. Value objects are flattened here so clients never see them. */
final class Responses {

    record Line(String sku, int quantity, int unitPriceCents) {
    }

    record OrderView(UUID id, String customerName, int totalCents, Instant createdAt, List<Line> lines) {
        static OrderView of(Order order) {
            return new OrderView(order.id(), order.customer().value(), order.total().cents(), order.createdAt(),
                    order.lines().stream()
                            .map(l -> new Line(l.sku().value(), l.quantity().value(), l.unitPrice().cents()))
                            .toList());
        }
    }

    record Product(String sku, String name, String color, String size, int priceCents) {
    }

    record CatalogItem(Product product, int available) {
        static CatalogItem of(ShopQueries.CatalogItem item) {
            var p = item.product();
            return new CatalogItem(
                    new Product(p.sku().value(), p.name(), p.color(), p.size(), p.price().cents()),
                    item.available());
        }
    }

    private Responses() {
    }
}
