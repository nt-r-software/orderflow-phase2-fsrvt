# ADR 0002: Pure domain with value objects

**Status:** accepted

**Decision.** `Money`, `Sku`, `Quantity`, `CustomerName`, `IdempotencyKey`, `Cart` and `Order` are records that reject
invalid states in their constructors and depend on `java.*` only. HTTP input is still validated at the edge for
shape and size.

**Alternatives.**
- *Primitives validated in services:* every caller has to remember to validate.
- *JPA entities as the domain:* persistence concerns and lazy loading leak into the rules.

**Trade-offs.** Conversions at each boundary (request → domain → rows → response). Some limits are checked twice,
at the edge and in the domain. "Stock never goes negative" is *not* a domain invariant: see ADR 0004.
