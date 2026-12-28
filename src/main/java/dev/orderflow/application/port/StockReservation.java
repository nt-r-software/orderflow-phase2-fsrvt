package dev.orderflow.application.port;

import dev.orderflow.domain.Quantity;
import dev.orderflow.domain.Sku;

/** The write side of inventory, separate from reading stock levels. */
public interface StockReservation {
    /** Atomically takes the units if, and only if, enough are available. */
    boolean reserve(Sku sku, Quantity quantity);
}
