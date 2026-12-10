# ADR-005: Libraries outside the core Spring Boot stack

- Status: Accepted
- Decision owners: Team

The assignment allows open-source libraries when they are listed in an ADR with a reason.

| Library | Used in | Reason |
|---|---|---|
| Spring Cloud Gateway | gateway | Required single entry point: routing, token check, forwarding headers. |
| Resilience4j (`resilience4j-spring-boot3`) + `spring-boot-starter-aop` | booking-service | Circuit breaker with fallback for the synchronous call to event-service; the annotation works through Spring AOP. |
| springdoc-openapi | all services, gateway | OpenAPI docs per service and one aggregated Swagger UI behind the gateway. |
| Flyway (`flyway-database-postgresql`) | all services | Versioned schema migrations; `ddl-auto=validate` only. |
| Testcontainers (PostgreSQL, Kafka) | tests | Integration tests against the real database and broker instead of in-memory substitutes. |
| Micrometer Prometheus registry | all services | Metrics endpoint scraped by Prometheus, including business metrics. |
