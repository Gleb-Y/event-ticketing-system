# Event Ticketing System

Microservice backend for buying tickets to events (concerts, plays, matches): users register and log in,
organisers publish events with seat maps, users book seats and pay (simulated). A failed payment cancels the
booking and releases the seats.

Stack: Java 21, Spring Boot 3.5, Maven multi-module, PostgreSQL, Apache Kafka, Spring Cloud Gateway,
Resilience4j, Flyway, Testcontainers, Prometheus, Docker Compose.

| Service | Port (inside Compose) | Owner | Responsibility |
|---|---|---|---|
| gateway | 8080 (published) | Gleb | Single entry point, routing, JWT check, correlation id |
| identity-service | 8081 | Kuanysh | Registration, login, JWT, roles USER / ORGANISER / ADMIN |
| booking-service | 8082 | Aset | Bookings, saga orchestrator (Kafka flow and compensation) |
| event-service | 8083 | Gleb | Events and seats (reserve / confirm / release) |
| payment-service | 8084 | Elzhan | Simulated payments |

Architecture: [docs/architecture.md](docs/architecture.md) · Business flow: [docs/flow.md](docs/flow.md) ·
Decisions: [docs/adr](docs/adr) · Ownership: [TEAM.md](TEAM.md)

## Run from a fresh clone

Requirements: Docker with Docker Compose. Java and Maven are needed only to build and test outside Docker.

```shell
git clone https://github.com/Gleb-Y/event-ticketing-system.git
cd event-ticketing-system
cp .env.example .env          # then replace the placeholder passwords and JWT_SECRET (32+ characters)
docker compose up --build
```

Wait until all containers are `healthy` (`docker compose ps`). Stop with `docker compose down`
(add `-v` to also delete the databases).

## URLs

| What | URL |
|---|---|
| API (gateway) | http://localhost:8080/api/v1/... |
| Swagger UI (all services) | http://localhost:8080/swagger-ui.html |
| Gateway health | http://localhost:8080/actuator/health |
| Prometheus | http://localhost:9090 |

The identity, booking, event, and payment services are not published on host ports.
Client API requests go through the gateway; Kafka also exposes `localhost:9092` for host-side tools,
and Prometheus is available at `localhost:9090`.

## Demo users

Seeded by identity-service, for local runs only. Log in with `POST /api/v1/auth/login`.

| Email | Password | Role |
|---|---|---|
| `user@demo.kz` | `user12345` | USER |
| `organiser@demo.kz` | `organiser12345` | ORGANISER (owns the seeded "Sample Event") |
| `admin@demo.kz` | `admin12345` | ADMIN |

## Demo scenario

Demo requests are split across these files:

- [http/identity.http](http/identity.http) covers registration, login, profile, and access-control checks.
- [http/booking.http](http/booking.http) covers successful and declined-payment bookings. Paste the USER access token
  from the login response into its `@token` variable.
- [Postman collection](postman/event-ticketing-system.postman_collection.json) covers the organizer event lifecycle,
  successful booking, and payment queries. Its `gatewayUrl` defaults to `http://localhost:8080`.

All client-facing API requests in these files go through the gateway. The declined-payment booking scenario is in
`http/booking.http`; it is not included in the Postman collection.

1. `docker compose up --build` from a fresh clone, show all containers healthy.
2. Register, log in, call a protected endpoint. Without a token: **401**. With a USER token on an ADMIN endpoint
   (`GET /api/v1/bookings`): **403**.
3. **Success path:** `POST /api/v1/bookings` with seat A-1 and `"paymentToken": "tok_visa"` → booking
   `SEATS_PENDING` → event-service reserves the seat → payment-service charges → booking `CONFIRMED`,
   seat `BOOKED` in event-service (`GET /api/v1/events/{id}/seats`), payment in payment-service.
4. **Failure path:** the same with seat A-2 and `"paymentToken": "tok_declined"` → payment declined → booking
   `CANCELLED`, seat back to `AVAILABLE`.
5. **Metric:** in Prometheus query `bookings_created_total`, `bookings_confirmed_total`, `bookings_cancelled_total`.
6. **Circuit breaker:** `docker compose stop event-service`, create a booking → **503** "Event service is temporarily
   unavailable" (fallback). `docker compose start event-service` → bookings work again.
7. **Dead-letter topic:** send a malformed message and read it from the DLT:

   ```shell
   docker compose exec kafka /opt/kafka/bin/kafka-console-producer.sh \
     --bootstrap-server localhost:29092 --topic payment-results
   > { this is not json
   docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh \
     --bootstrap-server localhost:29092 --topic payment-results.DLT --from-beginning
   ```

## Build and test

```shell
mvn verify
```

Runs unit tests, web-slice tests and Testcontainers integration tests (Docker must be running).

## Reused code

Code reused by a member from their own individual course project (SIS 1–4) is marked in the commit message.
