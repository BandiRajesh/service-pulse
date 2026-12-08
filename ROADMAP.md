# ServicePulse roadmap

Only checked items are implemented. Pick work by usefulness and testability,
not commit count. This project focuses on observability and incident lifecycle;
the companion LedgerFlow focuses on accounting consistency.

- [x] Heartbeat registration, stale detection, recovery, bounded registry, API validation.
- [x] Deterministic expiry, concurrency, and HTTP tests; Java 21 Maven CI.
- [ ] Registration lifecycle: add deletion with 404 behavior and capacity-recovery tests.
- [ ] Durable PostgreSQL registry: versioned migrations, Testcontainers restart
  and concurrency tests, and compatibility with the current HTTP contract.
- [ ] Durable incident lifecycle: open once on expiry, resolve on heartbeat,
  preserve history across restart, and prove repeated scans do not duplicate incidents.
- [ ] OpenTelemetry ingestion: define an explicit supported signal subset, bound
  payload sizes, and test malformed data and tenant isolation.
- [ ] Alert delivery: retries with backoff, a transactional outbox, idempotent
  consumers, and simulated provider failures before introducing Kafka.
- [ ] Authentication, per-tenant quotas, pagination, operational metrics,
  documented backup/restore, and load tests before any public deployment.

Each milestone needs documented behavior, meaningful regression coverage, a
passing build, and clear limits. No delivery dates or activity quotas are promised.
