# ADR 0004: Reserve stock with one conditional UPDATE

**Status:** accepted (carried over from Phase 1)

**Decision.** `UPDATE stock SET available = available - :q WHERE sku = :sku AND available >= :q`, one row per SKU,
in SKU order. The port promises "all requested units or none"; a contract test holds the fake and JDBC to it.

**Alternatives.**
- *`SELECT … FOR UPDATE` then decide in Java:* the rule moves into the domain, with an extra round trip and longer locks.
- *Optimistic version column:* retries under exactly the contention that matters.
- *Stock aggregate loaded in memory:* purest model, needs one of the two above to be safe.

**Trade-offs.** The most important rule lives in SQL (backed by `CHECK (available >= 0)`). A very popular SKU
serialises its buyers. Reservations never expire because there is no payment step.
