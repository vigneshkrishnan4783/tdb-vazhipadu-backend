# TDB Vazhipadu Backend

Temple offering (*vazhipadu*) booking service built with **Java 17**, **Spring Boot 3.4**, **Spring Data JPA**, **Flyway**, and **PostgreSQL** (with an embedded H2 PostgreSQL-compatibility default profile for zero-setup execution and fast tests).

## Architecture & Engineering Principles

- **Exact Monetary Precision (`Money`)**: All currency amounts are validated to at most 2 decimal places and stored as integer minor units (`BIGINT` paise) with immutable order-line price snapshots so historical orders and financial reports match to the exact paisa.
- **Time Handling (UTC storage, IST accounting)**: All timestamps are persisted in UTC (`Instant` / `TIMESTAMPTZ`) via an injectable `Clock` bean. Business dates and finance daily collection windows are evaluated in Indian Standard Time (`Asia/Kolkata`).
- **Schema Governance**: Flyway manages all forward-only SQL migrations (`src/main/resources/db/migration`); Hibernate runs with `ddl-auto: validate` and `open-in-view: false`.
- **Consistent Error Contract**: All validation, domain, concurrency, and HTTP errors share a single JSON envelope (`timestamp`, `status`, `code`, `message`, `path`, optional `fieldErrors`).

## Prerequisites

- **Java 17** (or higher) — no global Maven installation required (uses Maven Wrapper `./mvnw`).
- **PostgreSQL 17** (optional; Docker Compose file included).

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

## Pull Requests

Links to the 4 feature PRs will be added as each problem is shipped:

- **P1 – Offerings and Orders API**: _(pending)_
- **P2 – Order Search, Stable Pagination & Indexing**: _(pending)_
- **P3 – Daily Limits & Concurrency Control**: _(pending)_
- **P4 – Cancellation & IST Daily Collection Report**: _(pending)_
