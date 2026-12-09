# Repository structure

The Maven reactor and module POMs are configured. Dockerfiles and Compose are placeholders; the profile files contain only connection templates. There are no database containers, tables, or Flyway migrations yet.

## Planned root layout

```text
pom.xml                         Maven parent, Spring Boot BOM, and module reactor
common/                         Shared error format, Kafka events, security utilities
gateway/                        Spring Cloud Gateway application
identity-service/               Users, organisers, authentication, roles
booking-service/                Bookings and core business process
event-service/                  Events and seat maps
payment-service/                Simulated payments
infra/                          Prometheus configuration and DB provisioning scripts
docs/                           Architecture, flows, ADRs, service documentation
http/                           Demo request collection
docker-compose.yml              Empty placeholder for the future local stack
.env.example                    Safe environment-variable template
TEAM.md                         Team and cross-cutting ownership
README.md                       Project overview and eventual run instructions
```

## Business-service layout

Use the same layout in identity-service, booking-service, event-service, and payment-service. Replace `base_package` with the package namespace chosen by the team.

```text
<service>/
├── pom.xml
├── Dockerfile
└── src/
    ├── main/
    │   ├── java/base_package/
    │   │   ├── web/
    │   │   │   ├── controller/
    │   │   │   └── dto/
    │   │   │       ├── request/
    │   │   │       └── response/
    │   │   ├── application/
    │   │   │   └── usecase/
    │   │   ├── domain/
    │   │   ├── persistence/
    │   │   │   ├── entity/
    │   │   │   ├── repository/
    │   │   │   └── config/
    │   │   ├── mapper/
    │   │   └── configuration/
    │   └── resources/
    │       ├── application.yml
    │       ├── application-dev.yml
    │       ├── application-test.yml
    │       ├── application-docker.yml
    │       └── db/migration/
    └── test/
        ├── java/base_package/
        │   ├── web/
        │   ├── application/
        │   ├── domain/
        │   └── integration/
        └── resources/
```

`web` owns controllers and API request/response DTOs. `application/usecase` owns use cases and transaction boundaries. `domain` owns aggregates, domain entities, value objects, and business rules. `persistence` owns JPA entities, repositories, and persistence configuration. `mapper` maps API, domain, and persistence models. `configuration` is for typed application configuration. The common module provides the shared error advice/format; add service-specific HTTP exception handling only if a real service need requires it.

Each service owns its database and Flyway migrations. Keep seed data in a separate migration. Do not use shared database scripts for service schema changes.

## Other module layouts

- `common`: Maven library with `error/`, `events/`, and `security/` packages, plus tests. It must not contain domain logic.
- `gateway`: Maven application with routing, security, and OpenAPI aggregation areas; it has its own runtime configuration and Dockerfile, but no business database or Flyway migrations.
- `infra/database/init`: database/user provisioning only. `infra/prometheus.yml` is the Prometheus scrape configuration.
- `docs/architecture.md`: context map, component diagram, and glossary.
- `docs/flow.md`: success and failure paths, including compensation.
- `docs/adr/`: at least two architecture decision records.
- `docs/services/`: service-specific notes.
- `http/`: request collection that exercises the full demo through the gateway.

## Requirements to implement later

Use Java 21, Spring Boot 3.x, Maven multi-module build with a parent BOM, PostgreSQL, Kafka, Spring Cloud Gateway, Resilience4j, and Docker Compose. Implement the `dev`, `test`, and `docker` profiles and typed `@ConfigurationProperties`; keep secrets in environment variables. The gateway is the client entry point, while each service validates tokens itself. Use Kafka for state changes and REST only for inter-service queries. The cross-service query must have timeouts, a circuit breaker, and a meaningful fallback.

The complete assignment also requires per-service OpenAPI docs aggregated behind the gateway, DTO validation, shared error formatting, Flyway-only schema management, domain/application and web-slice tests, Testcontainers integration tests, health probes, Prometheus metrics, and correlation-ID logging. See the supplied `Endterm_Group_Project_Requirements.docx` as the source of truth.

## Decisions still to record

Before implementation, agree on the concrete Kafka flow, event types/topics and keys; the synchronous query; the compensation and demo failure trigger; database isolation; and the package namespace. Record architectural decisions in ADRs.
