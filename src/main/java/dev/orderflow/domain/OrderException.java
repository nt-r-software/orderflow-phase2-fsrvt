package dev.orderflow.domain;

/** A business rejection. The domain says why; adapters decide how to present it. */
public class OrderException extends RuntimeException {

    public enum Reason { INVALID, UNKNOWN_PRODUCT, OUT_OF_STOCK, KEY_REUSED, NOT_FOUND }

    private final Reason reason;

    private OrderException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }

    public static OrderException invalid(String detail) {
        return new OrderException(Reason.INVALID, detail);
    }

    public static OrderException unknownProduct(Sku sku) {
        return new OrderException(Reason.UNKNOWN_PRODUCT, "Unknown product " + sku);
    }

    public static OrderException outOfStock(Sku sku) {
        return new OrderException(Reason.OUT_OF_STOCK, "Not enough stock for " + sku);
    }

    public static OrderException keyReused() {
        return new OrderException(Reason.KEY_REUSED, "Idempotency-Key was already used with a different request");
    }

    public static OrderException notFound() {
        return new OrderException(Reason.NOT_FOUND, "Order not found");
    }
}
