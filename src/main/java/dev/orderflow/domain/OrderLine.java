package dev.orderflow.domain;

public record OrderLine(Sku sku, Quantity quantity, Money unitPrice) {

    public Money total() {
        return unitPrice.times(quantity);
    }
}
