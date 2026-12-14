# Phase 1: One payment, from start to end

In this phase, the four empty programs learn to work together. At the end, this story works by itself:

1. Asha creates invoice INV-1042 for ₹1,500.
2. Ramesh pays. Our pretend bank sends the message "₹1,500 received".
3. One program collects the message.
4. Another program finds the matching invoice.
5. INV-1042 is marked as paid.

Before the programs can do this, they need a few things around them: a place to keep data and a way to send messages. These helpers are called **infrastructure**. A shop needs electricity and water before it can open, and this is the same idea. We set them up one at a time.

---

## Lesson 1: A place to keep the data

The files for this lesson are in the other repo, in `paymatch-config/platform/`.

### Part 1: What is a database?

If you write something on your hand, it is gone after a wash. If you write it in a register, it is there next year.

A program's own memory is like your hand. When the program stops, everything in it is gone. A **database** is the register. It keeps the data safe even when the program stops.

Inside a database, data is kept in **tables**, like sheets in Excel. Our invoice table will look something like this:

| invoice_no | customer | amount | status |
| --- | --- | --- | --- |
| INV-1042 | Ramesh Kumar | 1500.00 | OPEN |
| INV-1043 | Sunita Rao | 2000.00 | PAID |

The database program we use is called **PostgreSQL**, or **Postgres** for short. It is free, and many companies use it.

### Part 2: Why three databases?

In an office, each person has their own cupboard with their own key. The person who writes invoices cannot open the bank person's cupboard. If they need something, they ask.

Why so strict? Imagine that billing could write in reconciliation's register. One day reconciliation changes how its register looks. Suddenly billing breaks, and nobody knows why. With locked cupboards, this cannot happen.

So each service has its own database and its own user name:

- billing uses `billing_db` and signs in as `billing_user`
- bank-connector uses `connector_db` and signs in as `connector_user`
- reconciliation uses `recon_db` and signs in as `recon_user`

The bank-simulator only sends messages, so it needs no database.

### Part 3: What is Docker?

Installing a database by hand takes many steps. You download it, click through an installer, set it up, and hope it works the same on the next laptop.

**Docker** makes this easier. Think of a ready-made meal from the shop:

- An **image** is the sealed meal box. Someone has already packed the program with everything it needs.
- A **container** is the meal, opened and on your table. It is a running copy of the image.

You can open the same box on any laptop and get the same meal. If you are done, you throw the container away, and your laptop stays clean.

### Part 4: The file that lists our containers

We could start each container by typing a long command. Instead, we write down what we want in a file called `docker-compose.yml`. **Docker Compose** reads that file and starts everything on the list. It is like giving a waiter a written order instead of shouting each item.

Here is the start of our order:

```yaml
name: paymatch

services:
  postgres:
    image: postgres:17.12
```

- `name: paymatch` is the name of the whole group. It keeps our containers apart from those of your other projects.
- `postgres:` is the name we give to this container.
- `image: postgres:17.12` says which sealed box to open. The number is the exact version. Without it, you could get a newer version next month that behaves differently.

### Part 5: The door to the container

```yaml
    ports:
      - "127.0.0.1:5433:5432"
```

Remember that a port is like a flat number. A container is like a separate building with its own flat numbers. Postgres lives in flat 5432 inside that building. You are outside, on your laptop, and cannot walk in directly.

This line builds a passage. Read it from left to right:

- `127.0.0.1` means "only this laptop may use the passage". Other people on your Wi-Fi cannot.
- `5433` is the door on your laptop.
- `5432` is the flat inside the container.

So when a program on your laptop knocks on door 5433, it reaches Postgres.

Why not use 5432 on both sides? Your laptop already has another Postgres, installed on Windows, living at 5432. Two programs cannot use the same door.

### Part 6: The locker for the data

```yaml
    volumes:
      - ./postgres/init.sql:/docker-entrypoint-initdb.d/init.sql:ro
      - pgdata:/var/lib/postgresql/data
```

A container is like a hotel room. When you check out, the room is cleaned, and anything you left is gone. That would be terrible for a register of payments.

So we keep the data in a locker outside the room. The locker is called a **volume**, and ours is named `pgdata`. The second line says: "Whatever Postgres saves in its data folder, keep it in the locker."

We tested this. We saved the number 42, removed the container, started a new one, and 42 was still there.

The first line is different. It lends one of our files, `init.sql`, to the container so that it can read it. `ro` means "read only": the container may read the file but not change it.

### Part 7: Where the passwords live

Each database user needs a password. Where do we write it?

Not in `docker-compose.yml`. That file goes into Git, and Git remembers everything forever. If you save a password even once and delete it the next day, anyone with the repo can still find it in the history. It is like writing your ATM PIN on a postcard.

So we use two files:

- **`.env`** holds the real passwords. Git is told to ignore it, so it stays on your laptop. This is why you do not see it in Git's list of changes.
- **`.env.example`** holds only the names, with nothing after the `=` sign. It goes into Git, so that anyone who copies the project knows what they must fill in.

Here is how one password travels, step by step:

1. `.env` has a line like `BILLING_DB_PASSWORD=some-long-secret`.
2. Docker Compose always looks for a file called `.env` next to `docker-compose.yml`. You do not have to tell it.
3. In `docker-compose.yml` there is this line:

```yaml
      BILLING_DB_PASSWORD: ${BILLING_DB_PASSWORD:?is missing, see .env.example}
```

4. `${BILLING_DB_PASSWORD...}` is like a blank in a form. Compose fills in the blank with the value from `.env`.
5. The part after `:?` is the message you see if the value is missing. Compose then refuses to start.
6. The value is handed to the container when it starts. A value handed to a program in this way is called an **environment variable**. It is like giving someone a note as they walk in.

### Part 8: The first-day instructions

On the first day in a new office, someone sets up the cupboards and hands out the keys. They do it once, not every morning.

`init.sql` is that list of first-day jobs. Postgres runs it only when its data locker is empty. It is written in **SQL**, the language for talking to databases.

For billing, it does four things:

```sql
\getenv billing_password BILLING_DB_PASSWORD
```

"Read the note you were given, and remember the password."

```sql
CREATE USER billing_user PASSWORD :'billing_password';
```

"Make a user called `billing_user` with that password." We never write the password itself here.

```sql
CREATE DATABASE billing_db OWNER billing_user;
```

"Make a database called `billing_db`. It belongs to `billing_user`."

```sql
REVOKE CONNECT ON DATABASE billing_db FROM PUBLIC;
```

"Lock the cupboard." This line surprises many people. By default, Postgres lets every user connect to every database. `PUBLIC` means "everyone". So this line says "take away the right to enter from everyone". The owner can still enter.

The same four steps are repeated for the other two services.

**Be careful here.** This file runs only once. If you change a password in `.env` next week, Postgres will not notice. It still has the old one.

### Part 9: Is it really ready?

A shop's lights may be on while the staff are still setting up. If you walk in too early, nobody can help you.

Postgres also needs a few seconds to set up. So we ask it again and again: "Are you ready?"

```yaml
    healthcheck:
      test: ["CMD", "pg_isready", "-h", "127.0.0.1", "-U", "postgres"]
      interval: 5s
      retries: 20
```

- `pg_isready` is a small tool that asks the question.
- `interval: 5s` means "ask every 5 seconds".
- `retries: 20` means "if it fails 20 times in a row, say that something is wrong".
- `-h 127.0.0.1` is a small but important detail. It means "knock on the front door". While Postgres is still doing its first-day jobs, it keeps the front door closed. So we only hear "ready" when the setup is finished.

### Part 10: Try it yourself

Run these from the `paymatch-config/platform` folder. Docker Desktop must be running.

**Start it, and wait until it is ready:**

```
docker compose up -d --wait
```

`up` means start. `-d` means "in the background", so you can keep using the terminal.

**See if it is running:**

```
docker compose ps
```

Look for the word `healthy`.

**Open billing's own cupboard:**

```
docker compose exec postgres psql -U billing_user -d billing_db -c "select current_user"
```

In plain words: "Go into the postgres container. As `billing_user`, open `billing_db`, and ask: who am I?" The answer is `billing_user`.

**Now try to open someone else's cupboard:**

```
docker compose exec postgres psql -U billing_user -d recon_db -c "select 1"
```

This time you get `permission denied for database "recon_db"`. The lock works.

**Stop it when you are done:**

```
docker compose stop
```

This switches the container off. Tomorrow you can start it again with the first command, and your data is still there.

You may also see `docker compose down` on the internet. It removes the container, but the data stays in the locker. Never add `-v` to it. `-v` means "throw away the locker too", and then your data is gone.

### Part 11: Could we have done it another way?

Yes. We could have started three separate Postgres programs, one for each service. Then the cupboards would even be in different buildings.

But each running Postgres uses some of your laptop's memory, and we need that memory for other tools later. One Postgres with three locked databases gives us the separation we need and costs less.

### Words from this lesson

- **Infrastructure:** the helpers our programs need around them.
- **Database:** a safe register for data.
- **Table:** one sheet inside a database.
- **Postgres:** the database program we use.
- **Docker image:** a sealed box with a ready-to-run program.
- **Container:** a running copy of an image.
- **Docker Compose:** starts all the containers listed in one file.
- **Volume:** a locker that keeps data when the container is gone.
- **Environment variable:** a note handed to a program when it starts.
- **SQL:** the language for talking to databases.
- **Health check:** asking a program "are you ready?" again and again.

---

## Lesson 2: A way for the programs to send messages

The file for this lesson is `paymatch-config/platform/docker-compose.yml`. We added two new parts to it: `kafka` and `kafka-init`.

### Part 1: Why send messages at all?

Asha needs to tell three teachers that the class is cancelled. There are two ways.

**Calling them.** Asha calls each teacher. If one does not pick up, Asha must remember to call again. While calling, Asha cannot do anything else.

**Writing in a WhatsApp group.** Asha writes one message and goes back to work. Each teacher reads it when they are free. If a phone is switched off, the message is still there when it is switched on again.

Our programs have the same choice. When reconciliation finds that Ramesh's ₹1,500 is for INV-1042, it must tell billing. What if billing is restarting at that moment? With a call, the news could be lost, and the invoice would stay unpaid. With a message in a group, billing reads it when it is back.

So our programs use groups.

### Part 2: What is Kafka?

**Kafka** is a program that keeps these groups. It works a lot like WhatsApp:

- A group is called a **topic**. Each topic is for one kind of news.
- A program that writes a message is called a **producer**.
- A program that reads messages is called a **consumer**.

One thing is very important. When you read a WhatsApp message, it does not disappear. Others can still read it. Kafka works the same way. Reading does not remove a message.

So how does a program know where it stopped reading? Think of a bookmark in a book. Kafka keeps a bookmark for each reader. If billing has read 10 messages and then restarts, it continues from number 11. Kafka's word for this place in the book is **offset**.

Kafka does not keep messages forever. Normally it removes them after 7 days.

### Part 3: Our three topics

Let us follow Ramesh's payment:

1. Asha creates INV-1042. Billing writes in the topic `billing.invoice.events`: "There is a new invoice, INV-1042, for ₹1,500."
2. Reconciliation reads it and remembers: "I should look out for a payment of ₹1,500."
3. Ramesh pays. The bank-connector writes in the topic `bank.transaction.received`: "₹1,500 has arrived."
4. Reconciliation reads it, finds INV-1042, and writes in the topic `recon.match.events`: "This payment is for INV-1042."
5. Billing reads that and marks INV-1042 as paid.

No program calls another one. Each one only reads and writes in topics.

For now, the topics are empty. Our programs will learn to use them in later lessons.

### Part 4: Counters inside a topic

At a railway station, one ticket counter means one long line. With six counters, six people are helped at the same time.

A topic can also have several counters. They are called **partitions**. `bank.transaction.received` has 6, and the other two topics have 3 each.

But there is a danger. Imagine two payments of ₹1,500 arrive for Sharma Classes in the same second. Two counters handle them at the same time. Both look at the list, both see INV-1042 unpaid, and both take it. Now one invoice has been given to two payments.

So we make a rule: **all payments for the same business go to the same counter.** There they stand in line, and are handled one after the other. The second payment sees that INV-1042 is already taken.

How does Kafka know which counter to use? Each message carries a small label, called a **key**. Kafka sends all messages with the same key to the same counter. For bank payments, the key will be the business, such as Sharma Classes.

### Part 5: The Kafka part of the file

```yaml
  kafka:
    image: apache/kafka:4.3.1
```

You know this from Lesson 1. It opens the sealed box with Kafka, version 4.3.1.

**The two jobs**

```yaml
      KAFKA_NODE_ID: 1
      KAFKA_PROCESS_ROLES: broker,controller
      KAFKA_CONTROLLER_QUORUM_VOTERS: 1@localhost:9093
```

Big companies run many Kafka servers together. Some do the job of **broker**: they store the messages. Others do the job of **controller**: they are the managers who keep track of which server does what.

We have only one server, so it does both jobs, like a small shop where the owner is also the cashier. These lines say: "You are server number 1. Do both jobs. The only manager is you."

**The three doors**

```yaml
      KAFKA_LISTENERS: INTERNAL://:9092,LAPTOP://:29092,CONTROLLER://:9093
      KAFKA_ADVERTISED_LISTENERS: INTERNAL://kafka:9092,LAPTOP://localhost:29092
```

This is the hardest part of the lesson, so take it slowly.

Think of a large hospital. You go to the reception and ask for the doctor. The reception does not treat you. It tells you where to go: "Room 12". Then you walk to Room 12.

Kafka does the same. A program first says hello. Kafka then answers: "To send messages, go to this address." And the program goes to that address.

The problem is that the right address depends on where you are standing:

- A program inside Docker can use the address `kafka:9092`. Inside Docker, each container can be reached by its name.
- A program on your laptop does not know anyone called `kafka`. It must use `localhost:29092`.

So we make separate doors, and each door gives the address that fits its visitors:

- `INTERNAL` is for programs inside Docker. It answers "come to `kafka:9092`".
- `LAPTOP` is for programs on your laptop. It answers "come to `localhost:29092`".
- `CONTROLLER` is only for Kafka's own manager. Nobody else uses it.

`KAFKA_LISTENERS` is the list of doors. `KAFKA_ADVERTISED_LISTENERS` is the list of addresses that Kafka gives to visitors.

The next three lines give small details about the doors:

```yaml
      KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: INTERNAL:PLAINTEXT,LAPTOP:PLAINTEXT,CONTROLLER:PLAINTEXT
      KAFKA_INTER_BROKER_LISTENER_NAME: INTERNAL
      KAFKA_CONTROLLER_LISTENER_NAMES: CONTROLLER
```

- `PLAINTEXT` means the messages are not locked with a secret code. This is fine here, because only your own laptop can reach this Kafka. A real company would lock them.
- The second line tells Kafka servers which door to use when they talk to each other.
- The third line tells Kafka which door belongs to the manager.

**Copies of the bookmarks**

```yaml
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
```

Kafka normally keeps 3 copies of everyone's bookmarks, on 3 servers. If one server breaks, nothing is lost. We have one server, so we ask for 1 copy. Without this line, Kafka would wait for two more servers that do not exist.

**No new topics by accident**

```yaml
      KAFKA_AUTO_CREATE_TOPICS_ENABLE: "false"
```

Imagine you type a wrong phone number, and the phone quietly saves it as a new contact. You send messages to it for a week, and nobody reads them.

Kafka can do this too. If a program writes to a topic that does not exist, Kafka can create it. One spelling mistake, and the messages go to a place where nobody looks. We turned this off. We tried writing to `practise` instead of `practice`, and Kafka answered that it has no such topic. An error you can see is better than a mistake you cannot see.

### Part 6: The helper that creates the topics

Since Kafka does not create topics by itself, someone must do it. That is the job of `kafka-init`. It is like a person who comes before the shop opens, puts labels on the shelves, and goes home.

```yaml
    depends_on:
      kafka:
        condition: service_healthy
```

"Wait until Kafka says it is ready. Only then start." You cannot put labels on shelves that are not there yet.

```yaml
        create() {
          /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --create --if-not-exists --topic "$$1" --partitions "$$2"
        }
        create billing.invoice.events 3
        create bank.transaction.received 6
        create recon.match.events 3
```

The first three lines teach the helper a small job called `create`. It needs two things: a name and a number of counters. `$$1` stands for the first thing, and `$$2` for the second.

The last three lines do the job three times. So `create billing.invoice.events 3` means "make a topic called `billing.invoice.events` with 3 counters".

`--if-not-exists` means "if it is already there, leave it alone". So it is safe to run this every time.

When the helper is done, Docker shows it as `Exited (0)`. This is not an error. `0` is how a program says "I finished, and all went well."

### Part 7: Try it yourself

Run these from the `paymatch-config/platform` folder in PowerShell. Start everything first:

```
docker compose up -d --wait
```

**See the three topics:**

```
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --list
```

You will see our three names. (Kafka may take a few seconds after the start to create them.)

Later you may also see a fourth name, `__consumer_offsets`. Kafka made that one for itself. It is where it keeps everyone's bookmarks.

**Make a topic to practise with:**

```
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --create --topic practice
```

**Write a message:**

```
"Ramesh paid 1500" | docker compose exec -T kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server kafka:9092 --topic practice
```

You will see nothing. The message has been sent.

**Read it:**

```
docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server kafka:9092 --topic practice --from-beginning --max-messages 1
```

You will see `Ramesh paid 1500`, and a few lines of extra information that you can ignore.

Now run the same reading command again. The message is still there. Reading did not remove it. That is the biggest idea in this lesson.

**Remove the practice topic:**

```
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --delete --topic practice
```

### Part 8: Closing for the day

There are two ways to stop, and they are different:

```
docker compose stop
```

This is like switching off the lights and going home. Everything stays in its place. Tomorrow you run `docker compose up -d --wait` and go on. **Use this one every day.**

```
docker compose down
```

This is like clearing out the room. The containers are removed. Postgres keeps its data, because we gave it a locker in Lesson 1. But Kafka has no locker, so its messages are gone. The three topics are made again at the next start, but they are empty.

We did not give Kafka a locker, because these are only practice messages and `stop` already keeps them.

### Part 9: Could we have done it another way?

Yes. The programs could call each other directly. That is simpler, and for a small system it is often the right choice. But then every program must be awake at the same time. With money, we do not want to lose news because one program was restarting.

You may ask: "We will also use IBM MQ in the next lessons. Is that not the same thing?" It is close, but there is one big difference. IBM MQ is like a letterbox: you take the letter out, and it is gone. Kafka is like a group chat: the message stays, and many can read it. Banks often use IBM MQ, so we use it only where we talk to the bank.

### Words from this lesson

- **Kafka:** a program that keeps messages, so that other programs can read them when they are ready.
- **Topic:** one group chat, for one kind of news.
- **Producer:** a program that writes messages.
- **Consumer:** a program that reads messages.
- **Offset:** the bookmark that shows how far a reader has come.
- **Partition:** one counter inside a topic. More counters mean more work at the same time.
- **Key:** the label on a message. The same key always goes to the same counter.
- **Broker:** a Kafka server that stores messages.
- **Controller:** the manager of the Kafka servers.
