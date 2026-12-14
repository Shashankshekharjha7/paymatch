# Learnings

One line per surprise. These become interview notes.

## Phase 0

- **IBM MQ starter follows Spring Boot's version.** Starter 4.1.2 was built for Boot 4.1.2, and IBM has not announced Boot 4.2 support. We tested it on Boot 4.2.0 against a real MQ 9.4.5.1 container: send, receive, rollback and redelivery all worked, so both versions are pinned.
- **WSL 2 takes memory from Windows.** The laptop has 16 GB, so `.wslconfig` limits Docker to 10 GB. Without the file, WSL picks its own limit. A change needs `wsl --shutdown` to take effect.
- **Only services become runnable jars.** `spring-boot-maven-plugin` goes in each service POM but not in `common`, because `common` is a library with no `main` method.
