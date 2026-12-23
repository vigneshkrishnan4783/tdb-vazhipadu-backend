# TDB Vazhipadu Backend

Temple offering (*vazhipadu*) booking service built with **Java 17**, **Spring Boot 3.4**, **Spring Data JPA**, **Flyway**, and **PostgreSQL** (with an embedded H2 PostgreSQL-compatibility default profile for zero-setup local execution and fast automated tests).

## Architecture & Engineering Principles

- **Exact Monetary Precision (`Money`)**: All currency amounts are validated to at most 2 decimal places (`>= 0.01 INR`) and stored as integer minor units (`BIGINT` paise) with overflow-checked arithmetic (`Math.addExact`, `Math.multiplyExact`). Order items snapshot offering names and unit/line prices so later catalogue price revisions never mutate historical orders or finance reports.
- **Time Handling (UTC storage, IST accounting)**: All timestamps are stored in UTC (`TIMESTAMPTZ` / `Instant`, truncated to microseconds) using an injectable `Clock` bean. Ritual dates and daily collection windows are evaluated in Indian Standard Time (`Asia/Kolkata`) using SARGable half-open UTC intervals `[startInclusive, endExclusive)`.
- **Schema Governance & Indexing**: Flyway owns all forward-only migrations (`V1`–`V4` in `src/main/resources/db/migration`); Hibernate runs with `ddl-auto: validate` and `open-in-view: false`. Composite B-Tree indexes prevent full table scans across counter lookups and daily collection queries.
- **Concurrency & Deadlock Prevention**: Daily quotas (`offering_daily_quotas`) are enforced under deterministic ascending-ID `PESSIMISTIC_WRITE` row locks (`SELECT ... FOR UPDATE`), eliminating phantom-read overselling, multi-item deadlocks, and concurrent double-cancellation quota drift.
- **Consistent Error Contract**: Every validation, domain, concurrency, and HTTP error returns the same JSON envelope (`timestamp`, `status`, `code`, `message`, `path`, optional `fieldErrors`).

## Prerequisites

- **Java 17** (or higher) — no global Maven installation required (uses Maven Wrapper `./mvnw`).
- **PostgreSQL 17** (optional; `docker-compose.yml` included).

## Running the Application

### Default (Embedded H2 in PostgreSQL Compatibility Mode — Zero Setup)

```bash
./mvnw spring-boot:run
```

- API base URL: `http://localhost:8080`
- OpenAPI / Swagger UI: `http://localhost:8080/swagger-ui.html`
- Health check: `http://localhost:8080/actuator/health`

### With PostgreSQL

```bash
docker compose up -d
SPRING_PROFILES_ACTIVE=postgres ./mvnw spring-boot:run
```

Environment variables supported by the `postgres` profile:
- `DB_URL` (default: `jdbc:postgresql://localhost:5432/vazhipadu`)
- `DB_USERNAME` (default: `vazhipadu`)
- `DB_PASSWORD` (default: `vazhipadu`)

## Running Automated Tests

```bash
./mvnw test
```

## API Overview

| Method | Endpoint | Purpose |
| --- | --- | --- |
| `POST` | `/api/v1/temples` | Register a temple |
| `GET` | `/api/v1/temples` | List temples |
| `POST` | `/api/v1/temples/{templeId}/offerings` | Create an offering (with optional `dailyLimit`) |
| `GET` | `/api/v1/temples/{templeId}/offerings?activeOnly=true` | List temple offerings |
| `PATCH` | `/api/v1/temples/{templeId}/offerings/{offeringId}` | Update name, price, active flag, or daily limit |
| `POST` | `/api/v1/temples/{templeId}/orders` | Place a multi-item order (server computes totals & enforces daily limits) |
| `GET` | `/api/v1/temples/{templeId}/orders` | Search orders by `date`, `status`, `phone` with offset (`page`/`size`) or keyset (`cursor`) pagination |
| `GET` | `/api/v1/orders/{orderId}` | Fetch an order by id |
| `POST` | `/api/v1/orders/{orderId}/cancel` | Cancel an order and release its daily limit |
| `GET` | `/api/v1/temples/{templeId}/reports/daily-collection?date=YYYY-MM-DD` | Finance daily collection report in IST (`Asia/Kolkata`), exact to the paisa |

## Pull Requests

Each problem was developed on its own branch from `main`, reviewed with an inline review comment addressed by a follow-up commit, and merged in order:

- **P1 – Offerings and Orders API**: [PR #1](https://github.com/vigneshkrishnan4783/tdb-vazhipadu-backend/pull/1) (`feature/p1-offerings-orders`)
- **P2 – Order Search, Stable Pagination & Indexing**: [PR #2](https://github.com/vigneshkrishnan4783/tdb-vazhipadu-backend/pull/2) (`feature/p2-order-search`)
- **P3 – Daily Limits & Concurrency Control**: [PR #3](https://github.com/vigneshkrishnan4783/tdb-vazhipadu-backend/pull/3) (`feature/p3-daily-limits`)
- **P4 – Cancellation & IST Daily Collection Report**: [PR #4](https://github.com/vigneshkrishnan4783/tdb-vazhipadu-backend/pull/4) (`feature/p4-cancellation-report`)
