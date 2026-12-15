# Phase 1 notes: one payment end to end

**Goal:** Ramesh pays ₹1,500 for invoice INV-1042, and the payment travels through every part of the system until INV-1042 is PAID:

```text
bank-simulator → IBM MQ → bank-connector → Kafka → reconciliation → Kafka → billing
```

**Infrastructure** means the programs our services need around them: a database (Postgres) and message brokers (Kafka, IBM MQ). They run in Docker, and their files are in `paymatch-config/platform/`.

---

## 1. Postgres: one database per service

**What we built:** one Postgres container with three databases, each with its own user.

**New words**

- **Database:** stores data on disk, so it survives a restart. Data is kept in **tables** of rows and columns.
- **PostgreSQL (Postgres):** the database we use.
- **SQL:** the language for creating tables and reading or writing data.
- **Docker image:** a packaged program with everything it needs, such as `postgres:17.12`.
- **Container:** a running copy of an image.
- **Docker Compose:** starts the containers described in `docker-compose.yml`.
- **Volume:** storage that Docker keeps outside the container. Deleting the container does not delete it.
- **Environment variable:** a named value given to a program when it starts, such as `BILLING_DB_PASSWORD`.
- **Health check:** a command Docker runs again and again to see if a container is ready.

**How it is split**

| Service | Database | User |
| --- | --- | --- |
| billing | `billing_db` | `billing_user` |
| bank-connector | `connector_db` | `connector_user` |
| reconciliation | `recon_db` | `recon_user` |

The bank-simulator stores nothing, so it has no database.

**Why:** a service cannot read or break another service's data. Services share data only through messages. The other choice was three Postgres containers: even more separate, but each one uses memory we need later.

**Code** (`docker-compose.yml`)

```yaml
name: paymatch

services:
  postgres:
    image: postgres:17.12
```

- `name`: groups our containers and keeps them apart from other projects on the laptop.
- `image`: an exact version, so it never changes without us knowing.

```yaml
    ports:
      - "127.0.0.1:5433:5432"
```

- The format is `laptop-address:laptop-port:container-port`. Postgres listens on 5432 inside the container, and we reach it at `localhost:5433`. A Postgres installed on Windows already uses 5432.
- `127.0.0.1` means only this laptop can connect, not other devices on the Wi-Fi.

```yaml
    volumes:
      - ./postgres/init.sql:/docker-entrypoint-initdb.d/init.sql:ro
      - pgdata:/var/lib/postgresql/data
```

- Line 1 gives our `init.sql` file to the container. `ro` means read-only.
- Line 2 keeps the database files in the volume `pgdata`. We tested it: the data was still there after the container was removed and created again.

**Passwords**

- `.env`, next to `docker-compose.yml`, holds the real passwords. Git ignores it, so it never reaches GitHub.
- `.env.example` has the same names with empty values. It is in Git, so others know what to fill in.
- Compose reads `.env` by itself and fills in lines like this one:

```yaml
      BILLING_DB_PASSWORD: ${BILLING_DB_PASSWORD:?is missing, see .env.example}
```

- `${...}` is replaced with the value from `.env`. If the value is missing, `:?` stops Compose with that message.
- **Why not write the password in the YAML?** Git keeps every version forever. A password committed once stays in the history even after you delete it.

**Code** (`postgres/init.sql`, the billing lines)

```sql
\getenv billing_password BILLING_DB_PASSWORD
CREATE USER billing_user PASSWORD :'billing_password';
CREATE DATABASE billing_db OWNER billing_user;
REVOKE CONNECT ON DATABASE billing_db FROM PUBLIC;
```

- `\getenv`: read the environment variable into a variable called `billing_password`.
- `CREATE USER` and `CREATE DATABASE ... OWNER`: make the user and its database.
- `REVOKE CONNECT ... FROM PUBLIC`: by default every user can connect to every database. This removes that, so only the owner can.
- Postgres runs this file only once, when the data volume is empty.

**Code** (the health check)

```yaml
    healthcheck:
      test: ["CMD", "pg_isready", "-h", "127.0.0.1", "-U", "postgres"]
      interval: 5s
      retries: 20
```

- Ask `pg_isready` every 5 seconds. After 20 failures in a row, the container is "unhealthy".
- `-h 127.0.0.1` checks over the network. During its first setup, Postgres does not accept network connections, so this says "ready" only after `init.sql` has finished.

**Try it** (folder `paymatch-config/platform`, Docker Desktop running)

| Command | What you see |
| --- | --- |
| `docker compose up -d --wait` | Starts in the background (`-d`) and waits until healthy |
| `docker compose ps` | `healthy` next to postgres |
| `docker compose exec postgres psql -U billing_user -d billing_db -c "select current_user"` | `billing_user` |
| `docker compose exec postgres psql -U billing_user -d recon_db -c "select 1"` | `permission denied for database "recon_db"` |
| `docker compose stop` | Stops the containers and keeps everything |

**Watch out**

- Changing a password in `.env` later does nothing, because `init.sql` has already run.
- `docker compose down` removes the containers but keeps the volume. `down -v` also deletes the volume, and the data is gone.

---

## 2. Kafka: messages between our services

**What we built:** one Kafka server and its three topics.

**New words**

- **Message broker:** a program that stores messages between programs, so the sender does not wait for the receiver.
- **Kafka:** the message broker between our services.
- **Topic:** a named list of messages of one kind.
- **Producer:** a program that writes messages. **Consumer:** a program that reads them.
- **Offset:** the position of a message in the list. Kafka remembers each reader's offset, so after a restart the reader continues where it stopped.
- **Partition:** a topic is split into partitions. Messages in one partition are read in order, and different partitions can be read at the same time.
- **Key:** a value on each message. Messages with the same key always go to the same partition.
- **Broker** and **controller:** the two jobs of a Kafka server. A broker stores messages, and a controller manages the Kafka servers.
- **KRaft:** Kafka's built-in way of managing itself. Older Kafka needed an extra program for this, called ZooKeeper.

**Why messages and not direct calls:** if billing is restarting at the moment reconciliation finds a match, a direct call fails and the news can be lost. A message waits in Kafka until billing reads it. Reading does not delete a message; Kafka keeps messages for 7 days by default.

**Our topics**

| Topic | Partitions | Written by → read by | Example message |
| --- | --- | --- | --- |
| `billing.invoice.events` | 3 | billing → reconciliation | INV-1042 created, ₹1,500 |
| `bank.transaction.received` | 6 | bank-connector → reconciliation | ₹1,500 received from Ramesh |
| `recon.match.events` | 3 | reconciliation → billing | the ₹1,500 is for INV-1042 |

The key will be the business, such as Sharma Classes. All its messages then go to one partition and are handled one after another. Two payments of ₹1,500 can then never both claim INV-1042 at the same time.

**Code** (`docker-compose.yml`, service `kafka`)

```yaml
      KAFKA_NODE_ID: 1
      KAFKA_PROCESS_ROLES: broker,controller
      KAFKA_CONTROLLER_QUORUM_VOTERS: 1@localhost:9093
```

- We have one server. It is number 1, does both jobs, and is the only controller.

```yaml
      KAFKA_LISTENERS: INTERNAL://:9092,LAPTOP://:29092,CONTROLLER://:9093
      KAFKA_ADVERTISED_LISTENERS: INTERNAL://kafka:9092,LAPTOP://localhost:29092
```

- **Listener:** a port Kafka listens on. We have three, each with a name.
- **Advertised listener:** the address Kafka tells a client to use. A client connects, Kafka replies "use this address from now on", and the client switches to it.
- Other containers reach Kafka as `kafka:9092`, because containers find each other by name. Programs on the laptop must use `localhost:29092`. So each listener gives out the address its clients can reach.
- `CONTROLLER` (9093) is only for Kafka's own management.

```yaml
      KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: INTERNAL:PLAINTEXT,LAPTOP:PLAINTEXT,CONTROLLER:PLAINTEXT
      KAFKA_INTER_BROKER_LISTENER_NAME: INTERNAL
      KAFKA_CONTROLLER_LISTENER_NAMES: CONTROLLER
```

- `PLAINTEXT`: no encryption and no login. Fine here, because only this laptop can reach Kafka.
- The other two lines say which listener the brokers use to talk to each other, and which one belongs to the controller.

```yaml
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
```

- Kafka saves the readers' offsets in its own topic, normally as 3 copies on 3 servers. We have one server, so we ask for 1 copy. Without this, Kafka waits for servers that do not exist.

```yaml
      KAFKA_AUTO_CREATE_TOPICS_ENABLE: "false"
```

- Writing to a misspelled topic gives an error, instead of quietly creating a new topic that nobody reads. We tested it with `practise` instead of `practice`.

**Code** (service `kafka-init`)

```yaml
    depends_on:
      kafka:
        condition: service_healthy
```

- Start only after Kafka is healthy.

```yaml
        create() {
          /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --create --if-not-exists --topic "$$1" --partitions "$$2"
        }
        create billing.invoice.events 3
        create bank.transaction.received 6
        create recon.match.events 3
```

- `create` is a small shell function. It takes a topic name (`$$1`) and a number of partitions (`$$2`). Compose needs `$$` to write a single `$`.
- `--if-not-exists`: skip a topic that is already there, so this is safe on every start.
- When it is done, Docker shows `kafka-init` as `Exited (0)`. Exit code 0 means success.

**Try it** (PowerShell, folder `paymatch-config/platform`; Git Bash changes the `/opt/...` paths)

1. List the topics: `docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --list`. You see our three names. Later you may also see `__consumer_offsets`, Kafka's own topic for offsets.
2. Make a practice topic: `docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --create --topic practice`
3. Write a message: `"Ramesh paid 1500" | docker compose exec -T kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server kafka:9092 --topic practice`
4. Read it: `docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server kafka:9092 --topic practice --from-beginning --max-messages 1`. You see `Ramesh paid 1500`.
5. Run step 4 again. The message is still there, because reading does not delete it.
6. Delete the practice topic: `docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --delete --topic practice`

**Watch out**

- `docker compose stop` keeps Kafka's messages. `docker compose down` deletes them, because Kafka has no volume. The topics come back at the next start, but empty.
- Kafka is not IBM MQ. In MQ, reading a message removes it from the queue. In Kafka, the message stays and many readers can read it. Banks use MQ, so we use MQ only where we talk to the bank.

---

## 3. Kafka UI: a web page for Kafka

**What we built:** a web page at `http://localhost:8086` that shows Kafka's topics, partitions, messages and readers.

**Why:** the command line shows one thing at a time. The page shows everything at once, and later we use it to watch messages flow through the topics. The other choice was only command-line tools, which are slower to learn with.

**Code** (`paymatch-config/platform/docker-compose.yml`, service `kafka-ui`)

```yaml
    image: kafbat/kafka-ui:v1.5.1
    depends_on:
      kafka:
        condition: service_healthy
```

- Kafbat Kafka UI, an exact version. Start it only after Kafka is healthy.

```yaml
      KAFKA_CLUSTERS_0_NAME: paymatch-local
      KAFKA_CLUSTERS_0_BOOTSTRAPSERVERS: kafka:9092
```

- **Cluster:** a group of Kafka servers that work together. Ours has one server.
- **Bootstrap server:** the first address a client connects to. Kafka UI runs inside Docker, so it uses the `INTERNAL` address `kafka:9092` (see note 2).
- `CLUSTERS_0` means "the first cluster". The tool can show several.

```yaml
      - "127.0.0.1:8086:8080"
```

- The page runs on 8080 inside the container. We open it at 8086, because another project on this laptop uses 8085.

**Try it** (folder `paymatch-config/platform`)

1. `docker compose up -d --wait`
2. Open `http://localhost:8086`. The cluster `paymatch-local` shows as online with 1 broker.
3. Click **Topics**. You see our three topics with 3, 6 and 3 partitions.
4. Repeat note 2, steps 2 and 3, then open the `practice` topic and click **Messages**. You see `Ramesh paid 1500`.

**Watch out**

- Kafka UI uses about 0.5 GB of memory. Stop it with `docker compose stop kafka-ui` when you do not need it.
- The page has no login. That is fine only because `127.0.0.1` keeps it on this laptop.

---

## 4. IBM MQ: where the bank's messages arrive

**What we built:** an IBM MQ queue manager called `QM1` with two queues for bank credits.

**New words**

- **IBM MQ:** a message broker that banks often use. Here it sits between the bank and our bank-connector.
- **Queue:** a list of messages. Reading a message removes it from the queue, so each message is handled once.
- **Queue manager:** the MQ server that owns the queues. Ours is `QM1`.
- **Channel:** the named entry that programs use to connect over the network. Ours use `DEV.APP.SVRCONN`, which comes with the image.
- **Persistent message:** a message MQ writes to disk, so it survives an MQ restart. A non-persistent message is kept only in memory.
- **Backout:** a failed read. The message goes back on the queue and MQ counts the failure.
- **Backout queue:** where a message goes after too many failed reads, so one bad message cannot block all the others.
- **MQSC:** MQ's command language for creating queues and setting rights.
- **Secret:** a password given to a container as a small file in `/run/secrets`, instead of an environment variable.

**How it works**

1. The bank (our bank-simulator) puts one message per credit on `PAYMATCH.BANK.CREDIT.IN`, for example "₹1,500 received, reference INV-1042".
2. The bank-connector reads it, saves it and sends it on to Kafka (Phase 1, step 6).
3. If the bank-connector fails on the same message 3 times, it moves the message to `PAYMATCH.BANK.CREDIT.BOQ`. A person looks at it there.

**Why MQ here and Kafka elsewhere:** banks deliver through MQ, so we use it only at the bank's side. After that, Kafka lets several services read the same message (see note 2).

**Code** (`paymatch-config/platform/mq/20-config.mqsc`)

```text
DEFINE QLOCAL('PAYMATCH.BANK.CREDIT.BOQ') REPLACE +
       DEFPSIST(YES) +
       DESCR('Bank credits that failed 3 times')
```

- Create the backout queue. `QLOCAL` is a queue stored on this queue manager. `+` continues the command on the next line.
- `REPLACE`: if the queue exists, update it and keep its messages. The container runs this file at every start, so it must be safe to repeat.
- `DEFPSIST(YES)`: messages are persistent unless the sender says otherwise. MQ's default is `NO`. We tested it: with `NO`, a message was lost when MQ restarted.

```text
DEFINE QLOCAL('PAYMATCH.BANK.CREDIT.IN') REPLACE +
       DEFPSIST(YES) +
       BOTHRESH(3) BOQNAME('PAYMATCH.BANK.CREDIT.BOQ') +
       DESCR('Bank credit notifications')
```

- `DEFPSIST(YES)`: a bank credit must never be lost in a restart.
- `BOTHRESH(3)`: the backout threshold, 3 failed reads.
- `BOQNAME(...)`: where the message goes after that. The Java MQ client in the bank-connector does the move.

```text
SET AUTHREC PROFILE('PAYMATCH.**') OBJTYPE(QUEUE) PRINCIPAL('app') +
       AUTHADD(PUT,GET,BROWSE,INQ)
```

- Give the user `app` the right to put, get, browse (read without removing) and inquire (read the queue's settings) on every queue whose name starts with `PAYMATCH.`. Without it, `app` gets "not authorized".

**Code** (`docker-compose.yml`, service `ibmmq`)

```yaml
    image: icr.io/ibm-messaging/mq:9.4.5.1-r1
    environment:
      LICENSE: accept
      MQ_QMGR_NAME: QM1
```

- IBM's free developer image. It will not start until you accept its licence. `MQ_QMGR_NAME` names the queue manager.

```yaml
    secrets:
      - mqAdminPassword
      - mqAppPassword
```

```yaml
secrets:
  mqAdminPassword:
    environment: MQ_ADMIN_PASSWORD
  mqAppPassword:
    environment: MQ_APP_PASSWORD
```

- Compose takes `MQ_ADMIN_PASSWORD` and `MQ_APP_PASSWORD` from `.env` and puts them in the container as `/run/secrets/mqAdminPassword` and `/run/secrets/mqAppPassword`. MQ reads them from there.
- `admin` manages MQ. `app` is the user our services connect as, and it can only use queues.
- **Why secrets:** MQ 9.4 marks password environment variables as deprecated. Kubernetes also gives passwords to containers as files, so this is how it will work in Phase 2 as well.

```yaml
      - "127.0.0.1:1414:1414"   # for programs
      - "127.0.0.1:9443:9443"   # web console
      - ./mq/20-config.mqsc:/etc/mqm/20-config.mqsc:ro
```

- 1414 is MQ's usual port for programs. 9443 is the web console.
- Our MQSC file goes into `/etc/mqm`, where the image runs every `.mqsc` file at start.

```yaml
      test: ["CMD", "chkmqready"]
```

- `chkmqready` comes with the image and succeeds when the queue manager is ready.

**Try it** (PowerShell, folder `paymatch-config/platform`)

1. `docker compose up -d --wait`
2. See the queues: `"DISPLAY QLOCAL('PAYMATCH.*') BOTHRESH BOQNAME CURDEPTH" | docker compose exec -T ibmmq runmqsc QM1`. `PAYMATCH.BANK.CREDIT.IN` shows `BOTHRESH(3)` and its backout queue. `CURDEPTH` is the number of messages on the queue.
3. Put a message: `"Ramesh paid 1500" | docker compose exec -T ibmmq /opt/mqm/samp/bin/amqsput PAYMATCH.BANK.CREDIT.IN QM1`. `amqsput` is a sample program that comes with MQ.
4. Get it: `docker compose exec -T ibmmq /opt/mqm/samp/bin/amqsget PAYMATCH.BANK.CREDIT.IN QM1`. You see `message <Ramesh paid 1500>`. It then waits 15 seconds for more and prints `no more messages`.
5. Run step 4 again. Now there is no message, because reading removed it. Compare with Kafka in note 2.
6. Web console: open `https://localhost:9443/ibmmq/console`. The browser warns about the certificate, because the image makes its own. Accept it, then log in as `admin` with `MQ_ADMIN_PASSWORD` from `.env`. Open `QM1`, then **Queues**.

**Watch out**

- The web console starts a few seconds after the container is healthy. If the page does not load, wait and try again.
- If a password is missing from `.env`, Compose stops with `environment variable "MQ_ADMIN_PASSWORD" required by secret ... is not set`.
- MQ has no volume. `docker compose stop` keeps persistent messages, and `down` deletes all of them. The queues are created again at every start.
- The backout queue works only if the reader uses a **transaction**, so a failed read puts the message back. The bank-connector will do this in step 6.
