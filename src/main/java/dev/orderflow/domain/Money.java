package dev.orderflow.domain;

/** An amount in euro cents. Never negative; arithmetic fails loudly instead of overflowing. */
public record Money(int cents) {

    public static final Money ZERO = new Money(0);

    public Money {
        if (cents < 0) {
            throw new IllegalArgumentException("Money cannot be negative: " + cents);
        }
    }

    public Money plus(Money other) {
        return new Money(Math.addExact(cents, other.cents));
    }

    public Money times(Quantity quantity) {
        return new Money(Math.multiplyExact(cents, quantity.value()));
    }
}
