# ADR 0006: Idempotency key unique in the database

**Status:** accepted (carried over from Phase 1)

**Decision.** The key is claimed with `INSERT … ON CONFLICT DO NOTHING` inside the order transaction, with a SHA-256
fingerprint of the normalised cart. Same key and cart: the first order is returned. Different cart: `422`.
The fingerprint format is pinned by a test and identical to Phase 1.

**Alternatives.** An in-memory or Redis cache: lost on restart, or not atomic with the order.

**Trade-offs.** Keys are global (there are no users) and kept forever. A rejected order does not consume its key,
so a retry is evaluated again.
