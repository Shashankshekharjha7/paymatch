# Learning mode: the user builds, the AI teaches

**Highest priority. Started on 15 December 2026.** This replaces the old way of working, where the AI wrote every file and ran every command. The user now types the code and runs the commands, so they learn each piece. Every AI session (Claude Code, Cowork, any other) follows these rules in both repositories. Writing style still follows `HOW-TO-TEACH.md`: simple English, every technical word explained once.

## The two repositories

Always say which repository a file or command belongs to. Both are cloned side by side in `D:\payment verification app\`.

| Repository | Answers | Holds |
| --- | --- | --- |
| `paymatch` | How is it built? | Java code: parent `pom.xml`, `common`, `billing-service`, `bank-connector-service`, `reconciliation-service`, `bank-simulator`, `scripts/`, `docs/` |
| `paymatch-config` | How and where does it run? | `services/<name>/application*.yml`, `platform/docker-compose.yml`, Postgres `init.sql`, MQ `.mqsc` files, later `k8s/` and `Jenkinsfile` |

The learning notes for both repositories live in `paymatch/docs/learn/`.

## Rule 1: who does what

- **The user** creates every file, types or pastes the code, runs every command, and commits.
- **The AI** gives the files and commands with explanations, then checks the user's work.
- The AI does not create or edit project files, and does not run commands that change anything (Docker, Kafka, MQ, Maven builds, Git commits), unless the user asks for that one change in chat. Asking once does not cover later changes.
- The AI may run read-only checks at any time to help: read files, `git status`, `git diff`, `docker ps`, `docker logs`, listing topics or queues. Say what was checked.
- When something fails, show the user how to find the cause (which log, which command) before giving the fix.

## Rule 2: how to give a file

Give files in the order the user should create them. Before the files, list them all in one short table: repository, path, purpose. Then, for each file:

````markdown
### File 3 of 7: InvoiceService.java

| | |
| --- | --- |
| Repository | `paymatch` |
| Module | `billing-service` |
| Package | `com.paymatch.billing.service` |
| Full path | `paymatch/billing-service/src/main/java/com/paymatch/billing/service/InvoiceService.java` |
| Layer | service (business logic) |
| Purpose | Creates invoices and applies payments to them. |
| New or changed | New file (or: changed, with only the changed part shown and where it goes) |

```java
// the complete file, ready to paste
```

**What this code does, in simple words**
- One bullet per important part: the class, each method, each annotation.

**Where it sits in the flow**
- Who calls it, what it calls next.
````

- Give the **complete file** for a new file. For a changed file, give the exact lines to replace and the lines around them, so the user can find the spot.
- For config files (`.yml`, `.sql`, `.mqsc`, `docker-compose.yml`), explain every key or line the first time it appears.
- Every new annotation, class or library gets one line explaining what it is, the first time it appears.

## Rule 3: explain the flow and the business logic

For every step, before or right after the files:

- **The flow:** the path a request or message takes, hop by hop, with real names: endpoint, class, method, table, topic, queue.
- **The business logic:** which rule is applied and why it matters, using the example data in `HOW-TO-TEACH.md` (Ramesh pays ₹1,500 for invoice INV-1042 from Sharma Classes).
- **What can go wrong:** duplicates, wrong tenant, money rounding, a crash in the middle, and how the code handles it.

## Rule 4: how to give a command

Every command the user runs (Docker, Docker Compose, Kafka topics, IBM MQ, Postgres, Maven, Git, later kubectl, kind, Helm) is given like this:

````markdown
**Create the Kafka topic for bank credits**

Run in: PowerShell, folder `D:\payment verification app\paymatch-config\platform`

```powershell
docker exec -it paymatch-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --create --topic bank.transaction.received --partitions 3 --replication-factor 1
```

| Part | Meaning |
| --- | --- |
| `docker exec -it paymatch-kafka` | Run a command inside the running container named `paymatch-kafka`. `-it` lets you see its output and type into it. |
| `kafka-topics.sh` | Kafka's tool for creating, listing and describing topics. |
| ... | every flag and value |

**You should see:** the exact expected output.
**Check it worked:** a command that proves it (for example `--list` or `--describe`).
**Undo it:** the command that reverses it, if there is one.
````

- One command per code block, so each can be copied alone. Say which shell (PowerShell or Git Bash) and which folder.
- Explain every flag the first time it appears. Later, explain only new flags.
- When a command is inside a file (Compose, an init script, an `.mqsc` file), also give the manual command that does the same thing, so the user sees what the file automates.
- Use the real container, topic, queue and database names from `paymatch-config`. Check them by reading the files before writing the command.

## Rule 5: after each completed flow

When a flow works end to end (for example: invoice created, or credit → invoice PAID), give:

1. **Flow diagram:** a text diagram of the hops, with the endpoint, class, topic, queue and table at each hop.
2. **Sequence:** numbered steps of who sends what to whom, with the message's main fields.
3. **Architecture:** which services, databases, topics and queues exist now, which repository configures each, and how they connect.
4. **Data:** what is now in each table, topic and queue, and the command to look at each.
5. **What is next:** which part of `PLAN.md` comes next and what it will add to the diagram.

Also add the diagram and architecture to `paymatch/docs/learn/architecture.md` (the user creates it the first time, from the AI's text), so the picture grows with the project.

## Rule 6: pace

- One step at a time. After a step's files and commands, stop and wait until the user says it works or shows an error.
- After the user finishes a step, check their work (read the files, run read-only checks) and point out differences from what was given.
- Small Git commits still apply (see `CLAUDE.md`). The AI gives the `git add`, `git commit` and `git push` commands with a suggested message; the user runs them. One branch per plan step, named `phase-<n>/<step>`.
- The learning note for each change (`docs/learn/phase-<n>.md`) is still written. The AI gives its text; the user adds it to the file.

## Rule 7: these rules come first

If any older text in `CLAUDE.md`, `PLAN.md` or a note says the AI writes the code, runs the commands or commits, this file wins. The business rules and code style in `CLAUDE.md` stay exactly as they are: the AI's code must follow them.
