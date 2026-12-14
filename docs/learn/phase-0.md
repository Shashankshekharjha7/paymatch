# Phase 0: Getting the workshop ready

Before a carpenter makes a table, they set up the workshop. They buy tools, clear the bench and check that everything works. No table yet.

Phase 0 is the same. We set up the tools and made four empty programs that start and do nothing else. The real work begins in Phase 1.

Run the commands in this lesson from the `paymatch` folder.

---

## Lesson 1: Why four programs and not one?

### From daily life

Think of a small office:

- One person writes invoices and keeps the register of who has paid.
- One person collects letters from the bank.
- One person compares the bank letters with the invoices and says "this payment is for that invoice".

If the person who collects bank letters is sick today, the first person can still write invoices. The whole office does not close.

### In PayMatch

Each of these people is a separate program. A program that runs all the time and does one job for others is called a **service**.

- **billing-service** writes invoices and remembers which ones are paid.
- **bank-connector-service** collects payment messages from the bank.
- **reconciliation-service** finds which invoice a payment belongs to. "Reconciliation" is an accounting word. It means comparing two lists to see if they agree.
- **bank-simulator** pretends to be the bank. A real bank will not send us test payments, so this program plays the part.

Building a system from several small programs like this is called **microservices**.

### Why not one big program?

One big program is easier to start with, and for a small business it can be the better choice. Many small programs are more work to run. We chose them because you want to learn the tools that companies use to run many programs together.

---

## Lesson 2: Git, the save button with a memory

### From daily life

In a video game you save your progress. If you lose later, you go back to the last save.

### In PayMatch

**Git** does this for code. Four words matter:

- A **repository** (or "repo") is a project folder that Git watches.
- A **commit** is one save point. It has a short message that says what changed.
- A **branch** is a separate copy of the work where you can try something. If it goes well, you bring it back into the main copy. If not, you throw it away, and the main copy was never touched.
- **GitHub** is a website that keeps a copy of your repos, so they are safe if your laptop breaks.

Our main copy is the branch called `main`. The four empty programs were made on a branch called `phase-0/maven-skeleton`.

### Why do we have two repos?

Think of a cake recipe. The recipe is the same everywhere. But each kitchen has its own note: "our oven is on the left, the sugar is on the top shelf".

- `paymatch` is the recipe. It holds the code.
- `paymatch-config` holds the notes for each kitchen. It holds the settings.

Example: on your laptop, the database is at one address. Later, on the bigger system, it will be at another address. The program stays exactly the same. Only the note changes.

### Try it

```
git log --oneline
```

You will see one line per save point, with the newest at the top. Each line starts with a short code, like `8e5a77d`. That code is the name of the save point.

---

## Lesson 3: Maven, the shopping helper

### From daily life

To cook, you do not grow your own wheat. You buy flour. You write a shopping list, someone brings the items, and then you cook.

### In PayMatch

Programmers also use ready-made parts. A ready-made piece of code is called a **library**. For example, we did not write the code that answers a web browser. We use a library for it.

**Maven** is the helper. You write the shopping list in a file called `pom.xml`. Maven then does four things:

1. It downloads the libraries on the list.
2. It turns our Java code into a form the computer can run. This is called **compiling**.
3. It runs our tests.
4. It packs everything into one file called a **jar**. A jar is like a lunch box: everything the program needs is inside.

### Why versions matter

You buy a new phone, and your old charger does not fit. Both are fine, but not together.

Libraries are the same. Version 4 of one may not fit version 2 of another. So we do not choose each version ourselves. At the top of `pom.xml` we write:

```xml
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.2.0</version>
    <relativePath/>
</parent>
```

In plain words: "Use the list made by the Spring Boot team, version 4.2.0." They have already tested hundreds of libraries together. It is like ordering a set meal, where the cook has checked that the dishes go well together.

### The menu and the order

Further down there is a part called `dependencyManagement`. Think of it as the menu on the wall of a restaurant. It says which dishes exist, and which version. Nothing comes to your table until you order.

IBM MQ is on our menu, but no service has ordered it yet. So no service contains it. The bank services will order it in Phase 1.

### Try it

```
mvn verify
```

This builds and tests everything. It can take a minute. At the end you should see `BUILD SUCCESS`.

---

## Lesson 4: The shared drawer called `common`

### From daily life

In an office, everyone uses the same leave form. It is kept in one shared drawer. If each person drew their own form, the forms would soon be different, and nobody could read the others'.

### In PayMatch

The services will send messages to each other, so they must agree on what a message looks like. We will keep that shared code in a folder called `common`. It is empty now. Phase 1 fills it.

Because the billing service needs `common`, Maven must build `common` first.

### Try it

```
mvn -pl billing-service verify
```

`-pl billing-service` means "build only billing". This fails. Maven says it cannot find `common`, because we told it to build nothing else. Now try:

```
mvn -pl billing-service -am verify
```

`-am` means "also make the things it needs". Now it works.

---

## Lesson 5: The code that starts a service

### From daily life

A car has thousands of parts, but you only turn one key. The car does the rest.

### In PayMatch

**Spring Boot** is a library that does the rest for us. Open `BillingApplication.java` in `billing-service`. The important part is this:

```java
@SpringBootApplication
public class BillingApplication {

    public static void main(String[] args) {
        SpringApplication.run(BillingApplication.class, args);
    }
}
```

Line by line:

- `@SpringBootApplication` is a label. In Java, a word that starts with `@` is a label stuck on the code for someone else to read. This one tells Spring Boot: "This is the starting point. Look in this folder for our code, and set up whatever we need."
- `public class BillingApplication` is the name of this piece of code.
- `main` is the front door. When you start any Java program, Java looks for `main` and begins there.
- `SpringApplication.run(...)` turns the key. Spring Boot starts, finds our code, and starts a web server. A **web server** is the part that waits for questions, such as those from your browser, and answers them.

### How does it know we want a web server?

It looks at what is in the box. Our shopping list has a web library, so Spring Boot thinks: "They packed web tools, so they want a web server." We tried removing that library. The program started and stopped again at once, because it had nothing to wait for.

---

## Lesson 6: Ports, the flat numbers of your computer

### From daily life

A building has one street address, but many flats. To reach a friend you need the address and the flat number.

### In PayMatch

Your laptop is the building. From inside the laptop, its address is always called `localhost`. Each running program lives in its own flat, and the flat number is called a **port**.

- billing-service lives at 8081
- bank-connector-service lives at 8082
- reconciliation-service lives at 8083
- bank-simulator lives at 8090

The number is written in a settings file called `application.yml`:

```yaml
server:
  port: 8081
```

We keep it in a settings file so that we can change the number without touching the code.

### Try it

First build everything with `mvn verify`. Then start billing:

```
java -jar billing-service/target/billing-service-0.0.1-SNAPSHOT.jar
```

Open `http://localhost:8081` in your browser. You will see a page that says "Whitelabel Error Page" and "status=404".

This is good news. 404 means: "I am here and I heard you, but I have nothing at that address." We have not built any pages yet.

Now leave it running, open a second terminal, and start the same program again. It stops with this message:

```
Web server failed to start. Port 8081 was already in use.
```

Two families cannot live in the same flat. Press `Ctrl+C` in the first terminal to stop billing.

---

## Lesson 7: A test that looks empty

### From daily life

Before a car leaves the factory, someone turns the key to see if the engine starts. They do not drive anywhere. But if it does not start, they know at once, and no customer gets a broken car.

### In PayMatch

A **test** is code that checks our other code. Open `BillingApplicationTests.java`:

```java
@SpringBootTest
class BillingApplicationTests {

    @Test
    void contextLoads() {
    }
}
```

- `@SpringBootTest` says: "Start the whole service before you run this test."
- `@Test` says: "This is a check. Run it."
- `contextLoads` has nothing inside it. It does not need anything. If the service cannot start, the test has already failed.

### Try it

Open `billing-service/src/main/resources/application.yml`. Change `port: 8081` to `port: abc`. Then run:

```
mvn -pl billing-service -am verify
```

The build fails, and the message says it could not turn "abc" into a number for `server.port`. The test caught the mistake before anyone used the program. Put the file back with:

```
git restore billing-service
```

---

## Lesson 8: Two small preparations

### Sharing the laptop's memory

Your laptop has 16 GB of memory. Memory is like a desk: the more things you have open, the fuller it gets. **Docker**, which you will meet in Phase 1, could take too much of the desk and make Windows slow. So we wrote a small file called `.wslconfig` in your user folder. It tells Docker to use at most 10 GB.

### Checking that two parts fit

We use Spring Boot 4.2.0, which is very new. The IBM MQ library we need was made for version 4.1. Remember the phone and the charger.

So we did not guess. We made a tiny test program, sent one message through a real IBM MQ, and made the program fail once on purpose. IBM MQ gave the message again, as it should. The parts fit, so we use them.

---

## Words from this phase

- **Service:** a program that runs all the time and does one job.
- **Microservices:** a system made of several small services.
- **Repository (repo):** a project folder that Git watches.
- **Commit:** a save point.
- **Branch:** a separate copy of the work, for trying something.
- **Library:** ready-made code that we use instead of writing it.
- **Maven:** the helper that downloads libraries, builds, tests and packs.
- **pom.xml:** Maven's shopping list.
- **Jar:** one file with the whole program inside.
- **Spring Boot:** a library that starts and connects the parts of a service.
- **localhost:** the name your laptop uses for itself.
- **Port:** the flat number of a running program.
- **Test:** code that checks other code.
