# Learnings

One line per surprise. These become interview notes.

## Phase 0

- **IBM MQ starter follows Spring Boot's version.** Starter 4.1.2 was built for Boot 4.1.2, and IBM has not announced Boot 4.2 support. We tested it on Boot 4.2.0 against a real MQ 9.4.5.1 container: send, receive, rollback and redelivery all worked, so both versions are pinned.
- **WSL 2 takes memory from Windows.** The laptop has 16 GB, so `.wslconfig` limits Docker to 10 GB. Without the file, WSL picks its own limit. A change needs `wsl --shutdown` to take effect.
- **Only services become runnable jars.** `spring-boot-maven-plugin` goes in each service POM but not in `common`, because `common` is a library with no `main` method.

## Phase 1

- **Port 5432 was already taken.** A Postgres installed on Windows uses it, so ours is on 5433.
- **Use `docker compose stop` every day, not `down`.** `down` removes the containers. Postgres keeps its data in a volume, but Kafka loses its messages, and each `down` and `up` leaves six empty unnamed volumes behind.
- **IBM MQ 9.4 wants passwords as secrets.** The variables `MQ_ADMIN_PASSWORD` and `MQ_APP_PASSWORD` still work but log "deprecated". Compose `secrets` with an `environment` source puts them in `/run/secrets/mqAdminPassword` and `mqAppPassword`, filled from `.env`.
- **MQ's web console starts a few seconds after the container is healthy.** The queue manager is ready first; the console answers a little later.
- **MQ queues are non-persistent by default (`DEFPSIST(NO)`).** A message put without saying otherwise was lost when MQ restarted. Our queues set `DEFPSIST(YES)`.
