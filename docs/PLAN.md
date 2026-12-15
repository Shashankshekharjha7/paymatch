# PayMatch learning-first build plan

Dec 14, 2026 · Shashank Shekhar Jha

> Status: approved on 14 December 2026. This file is the single source of truth.
> The answers to the review questions are at the end. The AI writes the code in this project, in small changes, each with a short note.

## Summary

PayMatch is built in six phases: groundwork, a thin end-to-end MVP, deployment to Kubernetes, CI/CD with GitHub Actions and Jenkins, full observability, and only then the deep business features. The original build plan packs all of this into 2 days; this plan keeps its product, architecture and data rules but reorders the work so each tool is learned on a small, working system before the code grows.

- **What PayMatch is:** a payment-reconciliation platform for Indian small businesses. It matches incoming UPI and NEFT credits to open invoices, chases unpaid invoices and exports receipts for accountants.
- **The MVP:** one payment travels bank simulator → IBM MQ → bank-connector → Kafka → reconciliation → Kafka → billing, which marks the invoice paid. Every hop exists from day one; the logic inside each hop is the simplest version that is still correct.
- **Configuration:** lives in a separate `paymatch-config` repository, one folder per service and one file per environment. Pipelines pick it up at deploy time, so no service carries environment configuration of its own.
- **Code style:** plain, layered Spring Boot code that any Java developer can follow, with the money, tenant and duplicate-payment rules kept strict from the first commit.

The questions at the end shaped Phase 0, and their answers are recorded there.

## Guiding principles

Seven rules settle every trade-off in this plan. When two of them conflict, a business rule beats simplicity, and simplicity beats cleverness.

1. **Width first, depth later.** Build every hop of the system thinly before making any hop deep. A tool is then learned on a small system that already works, so a failure points at the tool, not at fresh business code.
2. **Simple code, strict business rules.** The code uses the plainest Spring Boot style: controller → service → repository, constructor injection, records. The rules that protect money are never simplified away, because they are cheap on day one and expensive to retrofit (see Code structure and conventions).
3. **Configuration lives outside the code.** A service ships with only the settings it needs to start. Everything that differs per environment lives in `paymatch-config` and is attached at deploy time. Secrets live in no Git repository at all.
4. **Do it by hand once, then automate it.** Phase 2 deploys with plain `docker` and `kubectl` commands; Phase 3's pipelines run the same commands. A pipeline you cannot run by hand, you cannot debug.
5. **One green state at a time.** Each phase ends at a gate with a checkable result. No new phase starts while a test or a pipeline is red.
6. **Timebox and write it down.** If a tool blocks you for more than 45 minutes, take the fallback named in its phase and move on. Every surprise gets one line in `docs/LEARNINGS.md`; that file becomes your interview notes.
7. **Small changes, short notes.** The AI writes the code in small, atomic commits. Each one gets a short note in `docs/learn/`, in simple English with every technical word explained. You review each step as one pull request and decide when the next one starts. The details are in `CLAUDE.md`.

## What changes from the original build plan

The original plan's product, architecture and business rules are sound and stay as written. What changes is the order of work, the size of the first slice, how configuration and CI/CD are organised, and three tool choices.

**Kept exactly as written:** the product and its users; IBM MQ at the bank boundary and Kafka between services; one database per service; the Flyway schemas; the event envelope, topics and queues; the matching-engine specification; the error-code catalogue; the five test layers and the failure drills. They remain the reference for Phase 5.

| Area | Original plan | This plan | Why |
| --- | --- | --- | --- |
| Timeline | Everything in 2 days, with AI writing most of the code | 6 phases, each closed by a gate; no fixed deadline | Learning comes first; 2 days leaves no time to understand what was written |
| First slice | All 5 apps, security, all 3 matching rules, notifications | 3 services plus the simulator, exact-reference matching only, no login | Tools are learned on a small system that works |
| Order of work | Services, then observability, then Jenkins, then Kubernetes | MVP, then Kubernetes, then CI/CD, then observability, then full features | Once the pipeline exists, every later change ships through it and gets practised |
| Repositories | One repository holding code, `infra/` and `k8s/` | `paymatch` for code and builds; `paymatch-config` for all configuration and deployment files | Your requirement: one central place for every service's configuration |
| Service configuration | `application.yml` with `local` and `k8s` profiles inside each service | Files per service and environment in `paymatch-config`, mounted into pods at deploy time | Change configuration without rebuilding an image |
| CI/CD | Jenkins builds, tests and deploys | GitHub Actions builds, tests and pushes images; Jenkins deploys to Kubernetes | GitHub's hosted runners cannot reach a cluster on your laptop; each tool is learned for its strength |
| Container images | Jib, no Dockerfile | One short Dockerfile per service, from a shared template | You learn image layers and base images; Jib can replace it later |
| Image registry | Local registry on `localhost:5001` | GitHub Container Registry (GHCR) | GitHub Actions pushes there natively; kind pulls from it |
| Package layout | `api`, `domain`, `persistence`, `messaging`, `config`, `observability` | `controller`, `service`, `repository`, `entity`, `dto`, `messaging`, `config`, `exception` | The layout most Spring developers already know |
| Transactional outbox | Built in step 1 | Phase 5; the MVP publishes inside the database transaction | A known MVP gap, closed before any real user (see MVP scope) |
| Kafka retry topics and dead-letter topics | Day 1 | Phase 4, together with the alerts that watch them | Error tracking is learned next to the tools that show it |

**Risks found in the original plan**

- **Spring Boot 4.2 is about 4 weeks old** (released 19 November 2026). Phase 0 checks that the IBM MQ starter supports it; if not, use the newest Boot line it does support.
- **You are on Windows.** A Jenkins WAR running on Windows cannot run the `sh` steps in a Jenkinsfile without workarounds, so this plan runs Jenkins as a Linux container (the original's Option B). Shell scripts run in Git Bash.
- **Memory.** Postgres, Kafka, IBM MQ, kind, Jenkins, Splunk and 4–5 JVMs need the original plan's 16 GB minimum. Phase 0 checks this, and Splunk and Jenkins are started only when needed.

## MVP scope

The MVP proves one payment end to end through every piece of infrastructure the full product uses: Postgres, IBM MQ and Kafka, across three services and the bank simulator. Each service does the least that is still correct, so the deployment and observability phases work on the real topology from the start.

```text
MVP payment flow: one simulated credit turns an invoice PAID across MQ and Kafka

Accountant ──creates invoice──► billing-service ──InvoiceCreated (first)──► reconciliation-service
                                                  Kafka topic billing.invoice.events

bank-simulator                 plays the bank: puts one credit on MQ
   │  credit message (JSON)
   │  IBM MQ queue PAYMATCH.BANK.CREDIT.IN   (3 failed reads → backout queue)
   ▼
bank-connector-service         saves the credit, publishes it to Kafka
   │  BankTransactionReceived
   │  Kafka topic bank.transaction.received
   ▼
reconciliation-service         matches the upiRef to an open invoice
   │  PaymentMatched
   │  Kafka topic recon.match.events
   ▼
billing-service                applies the payment; invoice turns PAID
```

`InvoiceCreated` reaches reconciliation first, so the open invoice is already waiting when the credit arrives; billing is where the outcome lands.

| Component | In the MVP | Added in Phase 5 |
| --- | --- | --- |
| `common` | Event envelope and event records, error codes, one `ProblemDetail` exception handler | Outbox entity and publisher, contract tests |
| billing-service | Create and list customers; create an invoice with its `upiRef` and UPI link; get an invoice; publish `InvoiceCreated`; apply `PaymentMatched` under optimistic locking (`PAID` or `PARTIALLY_PAID`) | Login, JWT and JWKS, roles, QR code, cancel, `InvoiceUpdated` / `InvoicePaid` / `InvoiceCancelled`, outbox |
| bank-simulator | `POST /sim/credits` puts one credit message on MQ | Poison message (Phase 4), morning batch of 50 credits |
| bank-connector-service | Transacted JMS listener; validate; save to `bank_transactions`; publish `BankTransactionReceived` and wait for Kafka's acknowledgement; invalid messages saved to `rejected_messages` | REST endpoints for transactions, rejected messages and MQ status; queue-depth gauge (Phase 4) |
| reconciliation-service | `open_invoices` read model from `InvoiceCreated`; the REF_EXACT rule only (exact, partial, over-payment); unmatched otherwise; publish the decision | ALIAS_AMOUNT and AMOUNT_NAME rules, exception inbox, confirm and reject, payer aliases, audit log, reports, outbox |
| notification-service | Not built | Reminders and receipts through Mailpit |
| Infrastructure | Docker Compose: Postgres (3 databases), Kafka with its topics and Kafka UI, IBM MQ with the input and backout queues | Mailpit; observability tools arrive in Phase 4 |
| Tests | Unit tests for REF_EXACT and the UPI link builder; one Testcontainers integration test per service; `scripts/e2e.sh` | The original plan's full test tables |

**Tenant without login.** Every table and query carries `tenant_id` from the first commit. Until Phase 5 adds JWT, a `TenantContext` class returns one demo tenant that Flyway seeds; Phase 5 changes only that class to read the tenant from the token.

**Known MVP gaps, all closed in Phase 5 before any real user**

- No authentication: any caller can create invoices.
- Events are sent inside the database transaction and the code waits for Kafka's acknowledgement. A crash between the two can leave an event without its row, or the reverse. The transactional outbox removes this.
- Only payments carrying the invoice's `upiRef` match; everything else is recorded as unmatched.
- No reminders or receipts.

**The MVP is done when** `scripts/e2e.sh` creates a customer and an invoice, sends one simulated credit carrying its `upiRef`, and sees the invoice turn `PAID` within 10 seconds, and sending the same credit twice still leaves one match.

## Repositories and the central config repo

Two Git repositories split the system by question: `paymatch` answers *how is it built*, and `paymatch-config` answers *how and where does it run*. Clone both side by side in one workspace folder, because local runs read configuration straight from the sibling folder.

**`paymatch`: code and builds** (one Maven multi-module repository)

```text
paymatch/
├── pom.xml                      # parent: Spring Boot version, module list, plugin versions
├── common/                      # event records, error codes, ProblemDetail handler
├── billing-service/             # each service: pom.xml, Dockerfile, src/
├── bank-connector-service/
├── reconciliation-service/
├── notification-service/        # Phase 5
├── bank-simulator/
├── scripts/                     # e2e.sh, chaos.sh (run in Git Bash)
├── .github/workflows/ci.yml     # GitHub Actions: build, test, push images
├── CLAUDE.md                    # coding rules for the AI assistant
└── docs/                        # this plan, learn/ (lessons), LEARNINGS.md, runbook
```

**`paymatch-config`: every setting, for every service and environment**

```text
paymatch-config/
├── README.md                    # naming rules and how deployments pick files
├── services/
│   ├── shared/                  # applies to every service
│   │   ├── application.yml      # actuator, logging, Jackson: same everywhere
│   │   ├── application-local.yml  # IDE + Docker Compose hosts (localhost:29092 …)
│   │   └── application-dev.yml    # kind cluster hosts (kafka:9092 …)
│   ├── billing-service/         # same three file names, billing settings only
│   ├── bank-connector-service/
│   ├── reconciliation-service/  # includes the matching thresholds
│   └── bank-simulator/
├── k8s/
│   ├── base/                    # Deployment + Service per service, namespace
│   └── overlays/dev/            # kind: image tags, replicas, NodePorts
├── platform/
│   ├── docker-compose.yml       # local infrastructure for the IDE loop
│   ├── postgres/init.sql
│   ├── mq/20-config.mqsc
│   ├── prometheus/              # Phase 4: scrape config, alert rules
│   └── grafana/                 # Phase 4: provisioning, dashboards
└── Jenkinsfile                  # deploys what this repo describes
```

**Inside a service, `src/main/resources/application.yml` holds only** `spring.application.name` and safe defaults. No host, port, password or threshold that changes per environment lives in the code repository.

**How a service finds its configuration**

- **Both places:** Spring Boot reads two folders through `SPRING_CONFIG_ADDITIONAL_LOCATION`, first `services/shared/`, then the service's own folder, so a service file overrides a shared one. `SPRING_PROFILES_ACTIVE` (`local` or `dev`) picks the environment file.
- **Local IDE run:** the run configuration points those two locations at `../paymatch-config/services/...` and sets the `local` profile.
- **kind cluster:** at deploy time, Kustomize turns the same files into two ConfigMaps, mounted in the pod at `/config/shared/` and `/config/service/`. A changed file changes its ConfigMap's name hash, so Kubernetes restarts only the affected service.
- **Secrets:** a Git-ignored `.env` file locally; Jenkins credentials turned into a Kubernetes Secret at deploy time, read as environment variables such as `SPRING_DATASOURCE_PASSWORD`.

**How a release travels.** GitHub Actions builds and tests the code, pushes one image per changed service to GHCR, then commits the new image tag into `k8s/overlays/dev/` in `paymatch-config`. Jenkins polls `paymatch-config` and applies whatever changed: a new tag, a new setting, or both. The config repository's history is therefore a log of what ran where, and a rollback is a `git revert`.

```text
Release path: code is built once; configuration is attached at deploy time

paymatch (code repo)                         paymatch-config (config repo)
   │ on push and pull request                    ▲                │
   ▼                                             │ commits        │ polled for changes
GitHub Actions (CI) ─────────────────────────────┘ new tag        ▼
   │ build, unit + Testcontainers tests                         Jenkins (CD)
   │ image tagged with the commit                                 │ applies manifests,
   ▼                                                              │ ConfigMaps, Secret
GHCR (image registry) ──── image pulled ────►  kind cluster  ◄────┘
                                               Pod = image from GHCR
                                                   + /config/shared/ and /config/service/
                                               SPRING_PROFILES_ACTIVE=dev picks application-dev.yml
```

The image never changes between environments; only the configuration folder and the Secret attached to it do.

**Later, if wanted:** the `services/<name>/application-<env>.yml` layout is the one Spring Cloud Config Server reads, so a config server can serve the same repository at runtime with no file moves.

## Code structure and conventions

Every service has the same eight packages, and every piece of work follows one of two paths: an HTTP request goes controller → service → repository, and a message goes listener → service → repository. Once you know one service, you can read all of them.

```text
billing-service/src/main/java/com/paymatch/billing/
├── BillingApplication.java
├── controller/   InvoiceController, CustomerController
├── dto/          CreateInvoiceRequest, InvoiceResponse        (records)
├── service/      InvoiceService, PaymentService, UpiLinkBuilder
├── entity/       Invoice, Customer, InvoiceStatus             (JPA entities, enums)
├── repository/   InvoiceRepository, CustomerRepository        (Spring Data interfaces)
├── messaging/    InvoiceEventPublisher, PaymentMatchedListener
├── config/       KafkaConfig, BillingProperties               (@ConfigurationProperties record)
└── exception/    InvoiceNotFoundException, InvoiceNotPayableException
src/main/resources/
├── application.yml              # application name and safe defaults only
└── db/migration/V1__init.sql
```

**Simplicity rules**

1. **Thin edges.** Controllers and listeners only parse, validate and call one service method. Business logic and `@Transactional` live in services.
2. **Pure logic stays plain Java.** Classes such as `MatchingEngine` and `UpiLinkBuilder` carry no Spring annotations, so a table-driven unit test covers them in milliseconds.
3. **No hidden machinery.** Constructor injection only, no Lombok, no base classes, no generic repositories, no custom annotations or aspects. A little duplication between services is fine; only `common` is shared.
4. **Records for data.** DTOs, events and configuration properties are Java records.
5. **Typed configuration.** Each service reads its settings through one `@ConfigurationProperties` record, such as `paymatch.billing.*`, never scattered `@Value` fields.
6. **Names say what happens.** `applyPayment`, `findOpenInvoiceByUpiRef`; one public service method per use case.
7. **One error style.** Throw a specific exception carrying a PayMatch error code; the shared handler in `common` turns it into a `ProblemDetail`.
8. **Explain the why.** Each class opens with a short Javadoc saying why it exists, not what each line does.
9. **Keep the original plan's technical conventions:** Jackson 3 imports (`tools.jackson.*`), `RestClient`, `/api/v1` paths, an `eventId` on every event.

**Business rules that are never simplified**

| Rule | What it protects against |
| --- | --- |
| Money is `BigDecimal` with scale 2, stored as `NUMERIC(14,2)` | Rounding errors in amounts |
| `tenant_id` on every table and in every query | One business seeing another's data |
| Unique `(tenant_id, bank_ref)` and a `processed_events` table per consumer | One payment counted twice after a redelivery |
| `@Version` on invoices | Two payments overwriting each other's update |
| `Instant` in UTC everywhere; IST only for display | Wrong due dates around midnight |
| Validation on every request and every message | Bad data entering the ledger |
| UPI handles, account and phone numbers masked in logs | Personal data leaking into Splunk |

## Roadmap at a glance

```text
Tools are learned on a thin MVP before the code grows deep   (◇ = gate: the next phase starts only after it passes)

Build the skeleton
  Phase 0 · Groundwork                       tools, two repos, an empty multi-module build
     ◇ mvn verify green; every empty app starts
  Phase 1 · MVP walking skeleton             one credit through every hop, thinnest logic
     ◇ e2e turns an invoice PAID within 10 s
Learn the tools
  Phase 2 · Containers and Kubernetes        Docker images, kind cluster, deploy by hand
     ◇ e2e passes on kind; config edits need no rebuild
  Phase 3 · CI/CD                            GitHub Actions builds, Jenkins deploys
     ◇ a merged PR reaches kind with no manual step
  Phase 4 · Observability and error tracking metrics, traces, logs, alerts, failure drills
     ◇ one payment visible in Zipkin, Grafana and Splunk
Build in depth
  Phase 5 · Full application                 security, matching depth, inbox, notifications
     ◇ all tests and drills pass through the pipeline
```

Phases 2–4 come before any deep feature work, so each tool is learned on the thin MVP, and every Phase 5 feature then ships through a working pipeline with full visibility.

## Phase-by-phase plan

Each phase lists its steps in build order, what it teaches, and the gate that closes it. Tick the gate before starting the next phase.

### Phase 0: Groundwork

1. Check your RAM, and give Docker Desktop's WSL 2 engine 10–12 GB in `.wslconfig`.
2. Install Temurin JDK 25, Maven 3.9, Git for Windows, Docker Desktop, kubectl, kind, Helm and IntelliJ IDEA.
3. Create `paymatch` and `paymatch-config` on GitHub and clone them side by side.
4. Confirm versions: Spring Boot 4.2.x and an IBM MQ starter release that supports it. Pin both in the parent POM.
5. Write `CLAUDE.md` from this plan's conventions; agree one Git branch and pull request per step.
6. Create the parent POM, `common` and empty service modules that start.

**You learn:** Maven multi-module builds, Git branching, WSL 2 resource limits.

- [x] **Gate 0:** `mvn verify` is green, every empty app starts, both repositories are on GitHub. Passed on 14 December 2026.

### Phase 1: MVP walking skeleton

1. Local infrastructure in `paymatch-config/platform/docker-compose.yml`: Postgres with 3 databases, Kafka (KRaft) with its topics and Kafka UI, IBM MQ with the input and backout queues.
2. Configuration wiring: `shared` and per-service `application.yml` and `application-local.yml`; IntelliJ run configurations that point at them.
3. `common`: event envelope, the MVP's event records, error codes, the `ProblemDetail` handler.
4. billing: Flyway schema with the demo tenant, customers, invoices with `upiRef` and UPI link, `InvoiceCreated`.
5. bank-simulator: `POST /sim/credits`.
6. bank-connector: transacted JMS listener → validate → save → publish to Kafka and wait → commit.
7. reconciliation: read model, the REF_EXACT rule, `processed_events`, publish the decision.
8. billing: `PaymentMatched` listener applies the payment under `@Version`.
9. Tests: unit tests, one Testcontainers integration test per service, `scripts/e2e.sh`.

**You learn:** a Spring Boot service end to end, JPA and Flyway, JMS transactions and redelivery, Kafka keys, partitions and consumer groups, idempotent consumers, Testcontainers, external configuration.

- [ ] **Gate 1:** the e2e script turns an invoice `PAID` within 10 seconds, and a duplicate credit leaves one match.

### Phase 2: Containers and Kubernetes, by hand

1. One Dockerfile template (`eclipse-temurin:25-jre` base, non-root user, copy the jar), used by every service.
2. First deployment: the whole system in Docker Compose under an `apps` profile, with configuration folders mounted from `paymatch-config`.
3. Create the kind cluster: 1 control-plane and 2 worker nodes, NodePorts for billing and the simulator. Load local images with `kind load docker-image`.
4. Platform in kind: Postgres, Kafka and IBM MQ as single-replica StatefulSets, with `init.sql` and the MQSC file from ConfigMaps.
5. Services in kind: a Deployment and a Service each, probes on the management port, memory limits, ConfigMaps from `services/` mounted at `/config`, a Secret for passwords.
6. `deploy.sh` in `paymatch-config`: `kubectl apply -k k8s/overlays/dev`, then `kubectl rollout status`. These are the exact commands Jenkins will run.
7. Drills: change one setting in `paymatch-config` and redeploy without rebuilding; scale reconciliation to 2 and watch partitions move in Kafka UI; deploy a broken tag and `kubectl rollout undo`.

**You learn:** Dockerfiles and image layers, Compose networks and volumes, kind and kubectl, Deployments, Services, StatefulSets, ConfigMaps, Secrets, probes, Kustomize, rollouts and rollbacks.

**Fallback:** if kind blocks you past the timebox, make the Compose `apps` profile the deployment target for Phase 3 and return to kind afterwards.

- [ ] **Gate 2:** the e2e script passes against kind, and a configuration-only change reaches the pods with no image rebuild.

### Phase 3: CI/CD with GitHub Actions and Jenkins

1. `ci.yml` in `paymatch`: every pull request runs `mvn verify` (unit and Testcontainers tests) and publishes the test report.
2. On merge to `main`: build an image for each changed service, push it to GHCR tagged with the Git commit, then commit the new tag into `paymatch-config` using a fine-grained token stored as an Actions secret.
3. Protect `main`: merging needs a pull request and green CI.
4. Jenkins as a Linux container with kubectl and kustomize added, joined to the `kind` Docker network, with the cluster's kubeconfig stored as a credential.
5. `Jenkinsfile` in `paymatch-config`: poll the repository → create the Secret from Jenkins credentials → `kubectl apply -k` → `rollout status` → run `scripts/e2e.sh` → `kubectl rollout undo` if anything fails.
6. Drills: open a pull request that breaks a test (merge is blocked); release a tag whose readiness probe fails (Jenkins rolls back); change only a setting (only that service restarts).

**You learn:** GitHub Actions workflows, path filters, secrets and GHCR; Jenkins declarative pipelines, credentials and SCM polling; Git-driven deployments and automatic rollback.

- [ ] **Gate 3:** a merged pull request reaches kind with no manual step, and a broken release rolls itself back.

### Phase 4: Observability and error tracking

Each tool is wired first in the local loop, where feedback takes seconds, then shipped to kind through the pipeline. Every setting, dashboard and alert rule lives in `paymatch-config`.

1. Metrics: Actuator and the Micrometer Prometheus registry on the management ports; the custom metrics from the original plan that exist in the MVP.
2. Prometheus and Grafana: in Compose first, then `kube-prometheus-stack` in kind through Helm, with a `ServiceMonitor` per service. Three dashboards as JSON: business, messaging health, service health.
3. Tracing: Micrometer Tracing and Zipkin, Kafka observation turned on, and a check that the trace survives the MQ hop (copy `traceparent` by hand if it does not).
4. Logs: JSON lines carrying `traceId`, `spanId` and `tenantId`; the Splunk HEC appender; Splunk in Docker outside kind, reached through the `kind` network as in the original plan; the four saved searches.
5. Error tracking: the simulator's poison-message endpoint, the MQ backout queue, Kafka retry topics and dead-letter topics, `paymatch_errors_total`, and `traceId` in every `ProblemDetail`.
6. Alerts: the original plan's Prometheus rules and the Splunk error alert.
7. Drills: the original plan's five failure drills; until the morning-batch endpoint exists, send bursts of credits with a loop.

**You learn:** Micrometer, PromQL, the RED method, Grafana provisioning, distributed tracing across MQ and Kafka, structured logging and SPL, alert design, poison-message handling on two brokers.

**Fallback:** if memory runs short, keep Prometheus and Grafana in Compose and start Splunk only for the log steps.

- [ ] **Gate 4:** one simulated payment shows as one Zipkin trace across all four apps, a bump on the business dashboard, and Splunk lines under the same `traceId`; a poison message fires the backout alert.

### Phase 5: Full application, in feature slices

Each slice ships as code, tests, metrics and traces, its settings in `paymatch-config`, and a release through the pipeline.

1. Security: login, RS256 JWTs, JWKS, roles, tenant read from the token; the original plan's security test table.
2. Transactional outbox in billing and reconciliation, restoring `traceparent` when publishing.
3. Matching depth: the ALIAS_AMOUNT and AMOUNT_NAME rules; all nine engine test cases.
4. Exception inbox: list, confirm and reject; payer-alias learning; audit log.
5. Billing completion: QR code, cancel, `InvoiceUpdated`, `InvoicePaid` and `InvoiceCancelled`.
6. notification-service: reminder schedules and receipts through Mailpit.
7. Connector endpoints, the morning-batch scenario and the reconciliation summary report.
8. Hardening: contract tests, the load test, updated dashboards and alerts, README and runbook.

After Phase 5 comes the original plan's product roadmap: CSV statement upload, a small web UI and a pilot with real businesses.

- [ ] **Gate 5:** the original plan's test tables, security table and failure drills all pass on kind, delivered through the pipeline.

## Review questions and answers

**Answered on 14 December 2026:** every recommendation is accepted except question 7.

- **Question 7:** the alternative was chosen. The AI writes everything, and you review it and learn from it, because time is short. You will build the next project yourself.
- **Question 8:** the laptop has 16 GB.
- **Question 9:** no weekly hours given yet, so the phases stay undated.
- **Changed on 15 December 2026:** to go faster, you review each plan step as one pull request instead of approving every commit. The lessons became short notes in simple English, without long stories.
- **Changed again on 15 December 2026 (learning mode):** you now create every file and run every command yourself; the AI gives each file with its repository, package and purpose, explains the code, the flow and every command, and draws the flow and architecture after each completed flow. The rules are in `docs/learn/LEARNING-MODE.md`.

| # | Question | Recommendation | Alternative |
| --- | --- | --- | --- |
| 1 | Order of the learning phases | Kubernetes, then CI/CD, then observability, so observability work ships through the pipeline | Observability before Kubernetes: faster feedback, but the pipeline gets less practice |
| 2 | Code repository shape | One multi-module `paymatch` repository | One repository per service: closer to large teams, but `common` must be published as a Maven package |
| 3 | Roles of GitHub Actions and Jenkins | Actions builds and tests; Jenkins deploys | Both run the full pipeline, to compare the two tools side by side |
| 4 | Where Kubernetes manifests live | `paymatch-config`, next to the settings they use | `paymatch`, next to the code they deploy |
| 5 | Deployment targets | kind on your laptop only | Add a small cloud cluster later, which GitHub Actions could deploy to directly |
| 6 | Spring Cloud Config Server | Not needed; files are attached at deploy time | Add it in Phase 5 as an extra learning item, reading the same repository |
| 7 | Who writes the MVP code | You write Phase 1 by hand with AI as a reviewer; AI writes more from Phase 5 | AI writes everything and you review, as in the original plan |
| 8 | Your laptop's RAM | Confirm 16 GB or more | Below 16 GB: Splunk and Jenkins never run together, or Grafana Loki replaces Splunk |
| 9 | Time available per week | Tell me the hours, and I will add a target date to each gate | Keep the phases undated |
