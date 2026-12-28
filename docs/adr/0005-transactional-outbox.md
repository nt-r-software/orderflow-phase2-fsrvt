# ADR 0005: Transactional outbox and idempotent consumer

**Status:** accepted (carried over from Phase 1)

**Decision.** The event is stored in the order's transaction. A relay publishes it with `FOR UPDATE SKIP LOCKED`;
the consumer records the event id in the same transaction as its side effect. The wire format is a separate,
versioned record checked against `src/test/resources/contracts/order-placed.v1.json` on both sides.

**Alternatives.**
- *Publish during the request:* dual write, lost or phantom events.
- *Change data capture (Debezium):* no polling, but another service to run.
- *Kafka transactions:* do not cover the database write.

**Trade-offs.** At-least-once, delayed by up to the poll interval, outbox never purged. The relay holds its database
transaction while it waits for the broker. After 3 retries a record goes to the dead-letter topic and nothing replays it.
