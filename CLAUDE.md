# PayMatch code repository

Payment reconciliation for small businesses: Java 25, Spring Boot 4.2, Maven multi-module.
`docs/PLAN.md` is the source of truth. Settings live in the sibling repository `../paymatch-config`.

## Commands

- Build and test everything: `mvn verify`
- Build one service and what it needs: `mvn -pl billing-service -am verify`
- Run one service: `java -jar billing-service/target/billing-service-0.0.1-SNAPSHOT.jar`

## Learning mode comes first

This is the highest priority in the project. The user creates the files and runs the commands; the AI gives them with explanations and checks the result. Follow these rules in every reply:

@docs/learn/LEARNING-MODE.md

@docs/learn/HOW-TO-TEACH.md

**Write a note for every change.** Each commit adds its note to `docs/learn/phase-<n>.md`, in the same short style. The AI gives the note's text and the user adds it. The user studies the notes with Cowork, so they must make sense without our chat. A change is not finished until its note is written.

## How we work

This project exists so the user can learn. Since 15 December 2026 the user builds it by hand, step by step, following `docs/learn/LEARNING-MODE.md`. Where the rules below say "build", "commit", "push" or "open a pull request", the AI gives the exact files and commands and the user does it.

**Small, atomic commits**

- One commit holds one idea, and the build is green after it. If the message needs "and", split the commit.
- Never mix a refactor, a new feature and a settings change in one commit.

**One review per plan step**

- Before a step, list its small changes in a few lines.
- Build the whole step on its branch and commit each small change as you go. Do not stop to ask before each commit.
- At the end of the step, push the branch and open one pull request in each repository the step changed. Give the user the links, say which commit to read first, and mention anything that surprised us.
- The user reviews the pull request commit by commit and merges it. Only the user merges. If they ask for a change, make it on that step's branch.
- Start the next step when the user says go. It does not wait for the merge: make its branch from the previous step's branch, point its pull request at that branch, and move it to `main` once the earlier one is merged.

**Ground rules**

- Every commit in both repositories has one author: Shashank Shekhar Jha. Never add a `Co-Authored-By` line, another name or any mention of an AI to a commit or a pull request. The name and email are set inside each repository, so check `git config user.name` before you commit in a fresh clone.
- Both repositories are public. Before every push, check the changes for passwords, email addresses and personal details.
- One Git branch and one pull request per plan step, named `phase-<n>/<step>`. A step that changes only `paymatch-config` still puts its notes here, on a branch with the same name. Never commit to `main` directly.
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
