# ADR 0003: Transactions behind a UnitOfWork port

**Status:** accepted

**Context.** Order, stock and event must commit together, but the application must not depend on Spring.

**Decision.** Use cases wrap their work in `UnitOfWork.execute`; `SpringUnitOfWork` implements it with a
`TransactionTemplate`. Persistence writes use `Propagation.MANDATORY`, so calling them outside a unit of work fails.

**Alternatives.**
- *`@Transactional` on use cases:* shorter, but puts the framework in the application ring.
- *A transactional decorator per use case:* needs an interface per use case only to be decorated.

**Trade-offs.** One small interface and a lambda in each use case. No read-only or isolation options until one is needed.
The default isolation (read committed) is what the conditional update and `ON CONFLICT` rely on.
