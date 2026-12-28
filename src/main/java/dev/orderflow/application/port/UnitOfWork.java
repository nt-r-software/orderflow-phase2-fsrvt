package dev.orderflow.application.port;

import java.util.function.Supplier;

/** A transaction, without saying which technology provides it. A runtime exception rolls it back. */
public interface UnitOfWork {
    <T> T execute(Supplier<T> work);
}
