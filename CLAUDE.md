# PayMatch code repository

Payment reconciliation for small businesses: Java 25, Spring Boot 4.2, Maven multi-module.
`docs/PLAN.md` is the source of truth. Settings live in the sibling repository `../paymatch-config`.

## Commands

- Build and test everything: `mvn verify`
- Build one service and what it needs: `mvn -pl billing-service -am verify`
- Run one service: `java -jar billing-service/target/billing-service-0.0.1-SNAPSHOT.jar`

## Teaching comes first

This is the highest priority in the project, above speed. Follow these rules in every reply, not only in the lessons:

@docs/learn/HOW-TO-TEACH.md

**Write every lesson down.** Each change gets a lesson in `docs/learn/phase-<n>.md`, in the same simple style. The user studies it later with Cowork, so it must make sense without our chat. A change is not finished until its lesson is written. Quote code exactly as it is in the files, and run every "try it" command before you write it down.

## How we work

This project exists so the user can learn. The AI writes all the code; the user reads it, asks questions and decides when to move on.

**Small, atomic changes**

- One commit holds one idea, and the build is green after it. If the message needs "and", split the commit.
- Before a plan step, list the small changes it will be split into.
- Never mix a refactor, a new feature and a settings change in one commit.

**Wait for the user**

- Never commit without asking. Make one small change, get the build green, teach it, and leave it uncommitted so the user can review the complete code. List every new and changed file, because `git diff` does not show new files. Commit only after they say yes.
- A yes covers only the change they reviewed. Do not start the next change before this one is committed, so that two ideas never mix in one review.
- This applies to every file in both repositories, including documents and settings.
- Stop at the end of every plan step. Start the next one only when the user says to proceed.

**Ground rules**

- Every commit in both repositories has one author: Shashank Shekhar Jha. Never add a `Co-Authored-By` line, another name or any mention of an AI to a commit or a pull request. The name and email are set inside each repository, so check `git config user.name` before you commit in a fresh clone.
- One Git branch and one pull request per plan step, named `phase-<n>/<step>`. Never commit to `main` directly.
- Work only on the step that was asked for. Do not add services, tables, topics or endpoints the plan does not list; ask first.
- Do not change pinned versions without asking.
- Every method has a Javadoc of one short, simple sentence.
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
