package dev.orderflow.contract;

import dev.orderflow.Containers;
import dev.orderflow.application.port.OrderStore;
import dev.orderflow.application.port.StockReservation;
import dev.orderflow.application.port.UnitOfWork;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

@SpringBootTest(properties = "orderflow.outbox.scheduled=false")
@Import(Containers.class)
class JdbcPortContractTest extends PortContract {

    @Autowired UnitOfWork unitOfWork;
    @Autowired StockReservation stock;
    @Autowired OrderStore orders;
    @Autowired JdbcClient jdbc;

    @Override
    protected UnitOfWork unitOfWork() {
        return unitOfWork;
    }

    @Override
    protected StockReservation stock() {
        return stock;
    }

    @Override
    protected OrderStore orders() {
        return orders;
    }

    @Override
    protected void stockIs(int units) {
        jdbc.sql("UPDATE stock SET available = ? WHERE sku = ?").params(units, SKU.value()).update();
    }
}
