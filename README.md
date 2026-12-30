# ServicePulse

A Java 21 / Spring Boot service that accepts heartbeats and detects stale
services. This is the first working slice of an observability project. It does
not yet ingest traces, run network probes, send alerts, or use Kafka.

## Run

Requires a JDK 21 installation. The Maven wrapper downloads Maven 3.9.12 on its
first invocation; dependency downloads need internet access.

```sh
./mvnw clean verify
./mvnw spring-boot:run
```

The API binds to `127.0.0.1:8080`. Override with `SERVER_ADDRESS` and `SERVER_PORT`
only in a trusted environment; authentication and TLS termination are not built
in. The process health endpoint is `GET /actuator/health`.

## Try it

Register a service. Registration starts its first heartbeat window immediately.

```sh
curl -i -X POST http://localhost:8080/api/v1/services \
  -H 'Content-Type: application/json' \
  -d '{"name":"orders","timeoutSeconds":30}'
```

Copy the returned `id` into these requests:

```sh
curl -X POST http://localhost:8080/api/v1/services/ID/heartbeats
curl http://localhost:8080/api/v1/services/ID
curl http://localhost:8080/api/v1/services
curl http://localhost:8080/api/v1/incidents
```

| Request | Behavior |
| --- | --- |
| `POST /api/v1/services` | 201 and Location; unique trimmed name, timeout 1–86400 whole seconds |
| `POST /api/v1/services/{id}/heartbeats` | 200; refreshes server-received time and recovers stale service |
| `GET /api/v1/services/{id}` | Current service state; 404 for unknown ID |
| `DELETE /api/v1/services/{id}` | 204 with no body; removes the registration and frees its name and capacity; 404 for unknown ID |
| `GET /api/v1/services` | Snapshot sorted by name |
| `GET /api/v1/incidents` | Current stale services, computed at read time |

Names are unique ignoring case. Duplicate names return 409, invalid requests
return 400, and exceeding `PULSE_MAX_SERVICES` (default 1000) returns 503.
Use an integer JSON number for `timeoutSeconds`. Decimal numbers return 400.
Send one JSON object per registration. Extra JSON values return 400.
A service is STALE when current time is **at or past** lastSeen + timeout.
An incident here is a current state, not a durable incident history.

## Design and verification

The controller validates input, and a synchronized in-memory registry makes
registration and heartbeat updates atomic within one process. An injected Clock
keeps expiry tests deterministic; clock corrections do not move lastSeen
backwards. There is no outgoing network probing or background polling loop.

`./mvnw clean verify` runs JUnit, Mockito clock tests, concurrency tests, and
Spring Boot HTTP integration tests. CI runs the same check on pushes, pull
requests, manual dispatch, and a weekly schedule. Dependabot proposes Maven and
GitHub Actions updates; updates are not automatically merged.

## Current limits and next steps

All registrations disappear on restart. Registry capacity and single-process
locking intentionally bound this first slice; there is no persistence, pagination,
authentication, distributed coordination, or alert delivery.
Do not expose it publicly without access controls. See [ROADMAP.md](ROADMAP.md)
for acceptance criteria and the direction toward OpenTelemetry and incident
management. See [AI_USAGE.md](AI_USAGE.md) for transparent AI assistance and
[CONTRIBUTING.md](CONTRIBUTING.md) for contribution guidance.

Licensed under [Apache 2.0](LICENSE).
