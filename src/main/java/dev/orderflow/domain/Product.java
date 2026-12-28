package dev.orderflow.domain;

public record Product(Sku sku, String name, String color, String size, Money price) {

    public Product {
        if (price.cents() == 0) {
            throw new IllegalArgumentException("A product has a positive price: " + sku);
        }
    }
}
