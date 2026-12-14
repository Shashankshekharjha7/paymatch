# PayMatch code repository

Payment reconciliation for small businesses: Java 25, Spring Boot 4.2, Maven multi-module.
`docs/PLAN.md` is the source of truth. Settings live in the sibling repository `../paymatch-config`.

## Commands

- Build and test everything: `mvn verify`
- Build one service and what it needs: `mvn -pl billing-service -am verify`
- Run one service: `java -jar billing-service/target/billing-service-0.0.1-SNAPSHOT.jar`

## How we work

- One Git branch and one pull request per plan step, named `phase-<n>/<step>`. Never commit to `main` directly.
- Work only on the step that was asked for. Do not add services, tables, topics or endpoints the plan does not list; ask first.
- Do not change pinned versions without asking.
- Explain every method in one short, simple sentence.
- Every surprise gets one line in `docs/LEARNINGS.md`.

## Code style

- Flow: controller → service → repository, or listener → service → repository.
- Packages: `controller`, `dto`, `service`, `entity`, `repository`, `messaging`, `config`, `exception`.
- Controllers and listeners only parse, validate and call one service method. Logic and `@Transactional` live in services.
- Pure logic (`MatchingEngine`, `UpiLinkBuilder`) is plain Java with no Spring annotations.
- Constructor injection only. No Lombok, base classes, generic repositories or custom annotations.
- DTOs, events and configuration properties are records. Settings use one `@ConfigurationProperties` record per service.
- Errors: throw a specific exception with a PayMatch code; the handler in `common` turns it into a `ProblemDetail`.
- Jackson 3 (`tools.jackson.*`), `RestClient` (not `RestTemplate`), paths under `/api/v1`.
- Each class starts with a short Javadoc saying why it exists.

## Business rules, never simplified

- Money is `BigDecimal` with scale 2, stored as `NUMERIC(14,2)`. Never `double`.
- `tenant_id` is on every table and in every query.
- Duplicates are stopped by unique `(tenant_id, bank_ref)` and a `processed_events` table per consumer.
- `@Version` on invoices.
- Times are `Instant` in UTC; IST only for display.
- Validate every request and every message.
- Mask UPI handles, account numbers and phone numbers in logs.
- No host, password or per-environment value in this repository.
