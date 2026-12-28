package dev.orderflow.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;

/** What the customer asked for, normalised: one quantity per SKU, in SKU order. */
public record Cart(CustomerName customer, SortedMap<Sku, Quantity> items) {

    public record Item(Sku sku, Quantity quantity) {
    }

    public Cart {
        if (items.isEmpty()) {
            throw OrderException.invalid("An order needs at least one line");
        }
        items = Collections.unmodifiableSortedMap(new TreeMap<>(items));
    }

    // snippet:merge
    /** Repeated SKUs are merged BEFORE the per-SKU limit applies, so splitting lines cannot bypass it. */
    public static Cart of(CustomerName customer, List<Item> requested) {
        SortedMap<Sku, Integer> totals = new TreeMap<>();
        requested.forEach(item -> totals.merge(item.sku(), item.quantity().value(), Integer::sum));
        SortedMap<Sku, Quantity> items = new TreeMap<>();
        totals.forEach((sku, total) -> {
            if (total > Quantity.MAX) {
                throw OrderException.invalid("At most " + Quantity.MAX + " units of " + sku + " per order");
            }
            items.put(sku, new Quantity(total));
        });
        return new Cart(customer, items);
    }
    // end-snippet

    /** Fingerprint of the meaning of a request, used to detect a reused idempotency key. */
    public String fingerprint() {
        StringBuilder lines = new StringBuilder("{");
        items.forEach((sku, quantity) -> lines.append(lines.length() > 1 ? ", " : "")
                .append(sku.value()).append('=').append(quantity.value()));
        // Length prefix: a crafted name must not be able to imitate the line list.
        String canonical = customer.value().length() + ":" + customer.value() + lines.append('}');
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
