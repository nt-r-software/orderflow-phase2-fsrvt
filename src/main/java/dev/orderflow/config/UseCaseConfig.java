package dev.orderflow.config;

import dev.orderflow.application.FulfilOrder;
import dev.orderflow.application.PlaceOrder;
import dev.orderflow.application.RelayOutbox;
import dev.orderflow.application.ShopQueries;
import dev.orderflow.application.port.EventOutbox;
import dev.orderflow.application.port.EventPublisher;
import dev.orderflow.application.port.FulfilmentLog;
import dev.orderflow.application.port.OrderHistory;
import dev.orderflow.application.port.OrderStore;
import dev.orderflow.application.port.PendingEvents;
import dev.orderflow.application.port.PipelineStats;
import dev.orderflow.application.port.ProductCatalog;
import dev.orderflow.application.port.StockLevels;
import dev.orderflow.application.port.StockReservation;
import dev.orderflow.application.port.UnitOfWork;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Composition root: the use cases are plain classes, wired to adapters here and nowhere else. */
@Configuration
class UseCaseConfig {

    @Bean
    PlaceOrder placeOrder(UnitOfWork unitOfWork, ProductCatalog catalog, StockReservation stock,
            OrderStore orders, OrderHistory history, EventOutbox outbox) {
        return new PlaceOrder(unitOfWork, catalog, stock, orders, history, outbox, Clock.systemUTC());
    }

    @Bean
    ShopQueries shopQueries(UnitOfWork unitOfWork, ProductCatalog catalog, StockLevels stock,
            OrderHistory history, PipelineStats stats) {
        return new ShopQueries(unitOfWork, catalog, stock, history, stats);
    }

    @Bean
    RelayOutbox relayOutbox(UnitOfWork unitOfWork, PendingEvents pending, EventPublisher publisher) {
        return new RelayOutbox(unitOfWork, pending, publisher);
    }

    @Bean
    FulfilOrder fulfilOrder(UnitOfWork unitOfWork, FulfilmentLog log) {
        return new FulfilOrder(unitOfWork, log);
    }
}
