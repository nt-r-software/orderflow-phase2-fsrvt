package dev.orderflow.application;

import dev.orderflow.application.model.Pipeline;
import dev.orderflow.application.port.OrderHistory;
import dev.orderflow.application.port.PipelineStats;
import dev.orderflow.application.port.ProductCatalog;
import dev.orderflow.application.port.StockLevels;
import dev.orderflow.application.port.UnitOfWork;
import dev.orderflow.domain.Order;
import dev.orderflow.domain.OrderException;
import dev.orderflow.domain.Product;
import java.util.List;
import java.util.UUID;

/** Read-only use cases, kept apart from the ones that change state. */
public class ShopQueries {

    public record CatalogItem(Product product, int available) {
    }

    private final UnitOfWork unitOfWork;
    private final ProductCatalog catalog;
    private final StockLevels stock;
    private final OrderHistory history;
    private final PipelineStats stats;

    public ShopQueries(UnitOfWork unitOfWork, ProductCatalog catalog, StockLevels stock,
            OrderHistory history, PipelineStats stats) {
        this.unitOfWork = unitOfWork;
        this.catalog = catalog;
        this.stock = stock;
        this.history = history;
        this.stats = stats;
    }

    public List<CatalogItem> catalogue() {
        var available = stock.availability();
        return catalog.all().stream()
                .map(product -> new CatalogItem(product, available.getOrDefault(product.sku(), 0)))
                .toList();
    }

    public Order order(UUID id) {
        return unitOfWork.execute(() -> history.find(id).orElseThrow(OrderException::notFound));
    }

    public List<Order> recentOrders() {
        return unitOfWork.execute(() -> history.recent(20));
    }

    public Pipeline pipeline() {
        return stats.current();
    }
}
