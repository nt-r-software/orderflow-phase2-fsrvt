package dev.orderflow.contract;

import dev.orderflow.application.InMemoryShop;
import dev.orderflow.application.port.OrderStore;
import dev.orderflow.application.port.StockReservation;
import dev.orderflow.application.port.UnitOfWork;

class InMemoryPortContractTest extends PortContract {

    private final InMemoryShop shop = new InMemoryShop().product(SKU.value(), 1500, 0);

    @Override
    protected UnitOfWork unitOfWork() {
        return shop;
    }

    @Override
    protected StockReservation stock() {
        return shop;
    }

    @Override
    protected OrderStore orders() {
        return shop;
    }

    @Override
    protected void stockIs(int units) {
        shop.stock.put(SKU, units);
    }
}
