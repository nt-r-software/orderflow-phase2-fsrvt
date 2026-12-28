package dev.orderflow.domain;

import java.util.regex.Pattern;

/** Chosen by the client; the same key always means the same order. */
public record IdempotencyKey(String value) {

    public static final String FORMAT = "[A-Za-z0-9_-]{8,64}";
    private static final Pattern PATTERN = Pattern.compile(FORMAT);

    public IdempotencyKey {
        if (value == null || !PATTERN.matcher(value).matches()) {
            throw OrderException.invalid("Idempotency-Key must match " + FORMAT);
        }
    }
}
