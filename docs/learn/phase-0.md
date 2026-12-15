# Phase 0 notes: groundwork

**Goal:** install the tools, create the two repositories, and make four empty services that build and start.

Run the commands from the `paymatch` folder unless a note says otherwise.

---

## 1. Microservices: four programs instead of one

**New words**

- **Service:** a program that keeps running and does one job for other programs.
- **Microservices:** a system built from several small services. The opposite is a **monolith**, one big program that does everything.

**Our services**

- `billing-service`: customers and invoices. Marks an invoice PAID.
- `bank-connector-service`: receives payment messages from the bank.
- `reconciliation-service`: matches each payment to an invoice. "Reconciliation" means checking that two lists agree.
- `bank-simulator`: a fake bank for testing. It sends payment messages, because a real bank will not.

**Why:** one service can stop or change without stopping the others. The cost is more programs to run and connect. For a small product, a monolith is often the better choice. We use microservices to learn the tools companies use to run many services.

---

## 2. Git and the two repositories

**New words**

- **Repository (repo):** a project folder whose full history Git keeps.
- **Commit:** a saved snapshot of the files, with a message saying what changed.
- **Branch:** a separate line of commits. `main` is the main one. Work happens on another branch and is merged into `main` when it is ready.
- **Pull request (PR):** a request on GitHub to merge a branch into `main`. The changes are reviewed there first.
- **GitHub:** a website that stores Git repositories online.

**Our two repos**

- `paymatch` holds the code. The code is the same everywhere.
- `paymatch-config` holds the settings for each place the code runs. Example: the database address on the laptop is different from the one in Kubernetes later. Only the settings change, not the code.

**Try it:** `git log --oneline`

You see one line per commit, newest first. The first column, such as `8e5a77d`, is the commit's id.

---

## 3. Maven and the parent `pom.xml`

**New words**

- **Library (dependency):** ready-made code we use, such as a web server.
- **Maven:** the build tool. It reads `pom.xml`, downloads the libraries, compiles the code, runs the tests and packs a jar.
- **Compile:** turn Java source code into files that Java can run.
- **Jar:** one file that holds the program and the libraries it needs.
- **Module:** one sub-project. Our parent `pom.xml` lists five modules: `common` and the four services. Maven builds them together.

**Code** (`pom.xml`)

```xml
    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>4.2.0</version>
        <relativePath/>
    </parent>
```

- Use the library versions that Spring Boot 4.2.0 has tested together, so we do not pick hundreds of versions ourselves and get a mismatch.

```xml
    <dependencyManagement>
```

- Sets a library's version without adding it. A module gets the library only when its own `pom.xml` asks for it. IBM MQ is listed here, but no module uses it yet.

**The `common` module:** shared code, such as message formats and error codes, used by every service. It is empty now and filled in Phase 1. The services need it, so Maven builds it first.

**Try it**

- `mvn verify`: builds and tests everything. Ends with `BUILD SUCCESS`, after about a minute.
- `mvn -pl billing-service verify`: fails, because it cannot find `common`. `-pl` means "build only this module".
- `mvn -pl billing-service -am verify`: works. `-am` means "also build what it needs".

---

## 4. Starting a Spring Boot service

**New words**

- **Spring Boot:** a framework that sets up and starts a Java service with very little code. A **framework** is a library that calls your code, instead of your code calling it.
- **Annotation:** a label that starts with `@`. Tools such as Spring read it.
- **Web server:** the part that listens for HTTP requests, for example from a browser, and answers them.

**Code** (`billing-service/.../BillingApplication.java`)

```java
@SpringBootApplication
public class BillingApplication {

    /** Starts the app: Spring creates its objects, then the web server listens on port 8081. */
    public static void main(String[] args) {
        SpringApplication.run(BillingApplication.class, args);
    }
}
```

- `@SpringBootApplication`: marks the start class. Spring looks for our code in this package and below.
- `main`: where Java starts every program.
- `SpringApplication.run(...)`: starts Spring, which creates our objects and starts the web server.

**How Spring knows what to start:** it looks at the libraries the service has. This is called **auto-configuration**. The web library is there, so Spring starts a web server. When we removed that library, the app started and stopped at once, because nothing kept it running.

---

## 5. Ports

**New words**

- **localhost:** the name the laptop uses for itself.
- **Port:** a number that identifies one program listening on a machine. Two programs cannot listen on the same port.

**Our ports:** billing 8081, bank-connector 8082, reconciliation 8083, bank-simulator 8090.

**Code** (`billing-service/src/main/resources/application.yml`)

```yaml
server:
  port: 8081
```

The port is in a settings file, so it can change without changing the code.

**Try it**

1. Run `mvn verify`, then `java -jar billing-service/target/billing-service-0.0.1-SNAPSHOT.jar`.
2. Open `http://localhost:8081`. You see "Whitelabel Error Page" with status 404. **404** means the server is running but has nothing at that address. That is correct, because there are no endpoints yet.
3. Start the same jar in a second terminal. It stops with `Port 8081 was already in use`.
4. Press `Ctrl+C` in the first terminal to stop it.

---

## 6. The empty test

**New words**

- **Test:** code that checks other code. `mvn verify` runs every test.

**Code** (`billing-service/.../BillingApplicationTests.java`)

```java
@SpringBootTest
class BillingApplicationTests {

    /** Passes if Spring can start the app. The body is empty because a failed start fails the test. */
    @Test
    void contextLoads() {
    }
}
```

- `@SpringBootTest`: start the whole app before the test.
- `@Test`: this method is a test.
- The body is empty. If the app cannot start, the test fails, so a broken setting is caught during the build.

**Try it**

1. In `billing-service/src/main/resources/application.yml`, change `port: 8081` to `port: abc`.
2. Run `mvn -pl billing-service -am verify`. It fails, because "abc" is not a number for `server.port`.
3. Undo the change with `git restore billing-service`.

---

## 7. Two checks before Phase 1

- **Memory limit:** Docker on Windows runs inside **WSL 2**, a small Linux machine inside Windows. The file `.wslconfig` in your Windows user folder limits it to 10 GB of the laptop's 16 GB, so Windows stays fast.
- **Version check:** Spring Boot 4.2.0 is very new, and the IBM MQ library (4.1.2) was made for 4.1. We tested them together against a real IBM MQ: a message was sent and received, and a failed read put it back on the queue for a second try. They work, so we use them.
