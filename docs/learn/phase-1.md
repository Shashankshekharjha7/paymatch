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
docker compose down
```

Your data stays in the locker. But do not add `-v` at the end. `-v` means "throw away the locker too", and your data would be gone.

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
