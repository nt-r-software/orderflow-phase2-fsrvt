package dev.orderflow.domain;

/** Stock keeping unit. Ordered, so that every transaction locks stock rows in the same order. */
public record Sku(String value) implements Comparable<Sku> {

    public Sku {
        if (value == null || value.isBlank() || value.length() > 40) {
            throw OrderException.invalid("A SKU has 1 to 40 characters");
        }
    }

    @Override
    public int compareTo(Sku other) {
        return value.compareTo(other.value);
    }

    @Override
    public String toString() {
        return value;
    }
}
