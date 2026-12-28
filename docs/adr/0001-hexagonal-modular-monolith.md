# ADR 0001: Hexagonal modular monolith

**Status:** accepted

**Context.** Phase 1 grouped packages by feature. `OrderService` mixed rules, SQL and transaction handling, the web
layer queried the database directly, and nothing enforced any boundary.

**Decision.** One deployable, split into `domain`, `application` (use cases and ports) and `adapter.in` /
`adapter.out`, with `config` as the composition root. Dependencies point inwards, checked by ArchUnit.

**Alternatives.**
- *Layered controller → service → repository:* less code, but the rules still depend on persistence.
- *Maven multi-module:* the compiler enforces boundaries, at the price of build overhead for a very small project.
- *Microservices:* network failures, sagas and operations with no current benefit.

**Trade-offs.** More types and mapping than Phase 1. ArchUnit checks compiled dependencies only; it cannot tell
whether a rule sits in the right class. Ports exist only where a use case needs technology it must not know about;
use cases have no interfaces of their own because each has one implementation.
