# Architecture

## Bounded contexts

| Service | Context |
|---|---|
| identity-service | Users, organisers, authentication, and roles |
| booking-service | Bookings and the core business process |
| event-service | Events and seat maps |
| payment-service | Simulated payments |
| gateway | Client entry point, routing, and token checks |
| common | Shared error format, Kafka event classes, and security utilities only |

Each business service owns its PostgreSQL database and Flyway migrations. No service reads another service's tables. Clients call through the gateway; service state changes travel through Kafka, and direct service-to-service REST is reserved for queries.

## Component map

```text
Clients
   |
   v
Gateway ----> Identity service ----> Identity database
   |          Booking service -----> Booking database
   |          Event service -------> Event database
   |          Payment service -----> Payment database
   |
   +---- routes requests; checks and forwards JWTs

Business services <---- Kafka ----> Business services
Prometheus <-------- scrapes -------- Gateway and services
```

The exact service interaction edges, event contracts, and synchronous query must be agreed and documented before implementation. At least one Kafka business process must span two or three services and compensate on failure.

## Glossary

- **Aggregate:** domain consistency boundary whose invariants are enforced by its root.
- **Bounded context:** a service-owned domain model and vocabulary.
- **Compensation:** a follow-up business action that addresses a failed cross-service process.
- **Dead-letter topic:** destination for messages that remain unprocessable after the configured retry policy.

