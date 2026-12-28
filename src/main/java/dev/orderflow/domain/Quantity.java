package dev.orderflow.domain;

/** Units of one product in one order: 1 to {@value #MAX}. */
public record Quantity(int value) {

    public static final int MAX = 10;

    public Quantity {
        if (value < 1 || value > MAX) {
            throw OrderException.invalid("A quantity is between 1 and " + MAX);
        }
    }
}
