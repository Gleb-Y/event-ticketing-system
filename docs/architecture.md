# Architecture

## Bounded contexts

| Service | Context | Owns (database) |
|---|---|---|
| identity-service | Users, organisers, authentication, and roles | users, roles |
| event-service | Events and seat maps | events, seats |
| booking-service | Bookings and the core business process | bookings, booked_seats |
| payment-service | Simulated payments | payments, payment attempts |
| gateway | Client entry point, routing, and token checks | — |
| common | Shared error format, Kafka event classes, and security utilities only | — |

Each business service owns its PostgreSQL database and Flyway migrations. No service reads another service's tables.
Clients call only the gateway. State changes travel through Kafka; direct service-to-service REST is used only for queries.

## Context map

```mermaid
flowchart LR
    Client((Client)) -->|REST + JWT| GW[Gateway]
    GW --> ID[identity-service]
    GW --> EV[event-service]
    GW --> BK[booking-service]
    GW --> PM[payment-service]

    BK -->|"REST query: GET /events/{id}/seats<br/>timeouts + circuit breaker"| EV
    BK -->|"Kafka seat-reservation-commands<br/>reserve / confirm / release"| EV
    EV -->|"Kafka seat-reservation-results<br/>reserved / rejected"| BK
    BK -->|"Kafka payment-commands<br/>PaymentRequested"| PM
    PM -->|"Kafka payment-results<br/>succeeded / declined"| BK
    ID -.->|"JWT (HS256, shared key)<br/>validated by every service"| BK
    ID -.-> EV
    ID -.-> PM
```

Relationships:

- **identity → all services (published language: JWT).** identity-service issues tokens; every service validates them
  itself with the shared key and reads `sub` (user id) and `roles`.
- **booking → event (customer/supplier).** Synchronous query: booking-service reads the seats, prices and
  availability of an event. State changes go through Kafka: booking-service asks event-service to reserve, confirm
  or release seats. event-service owns the seat state; booking-service copies the price into the booking.
- **booking ↔ payment (events).** booking-service asks payment-service to charge a booking and reacts to the result.
- **booking-service is the saga orchestrator:** it keeps the state of every purchase and decides the next step or
  the compensation. See [flow.md](flow.md).

## Component diagram

```text
Clients
   |
   v
Gateway (8080) ----> identity-service (8081) ----> identity-db
   |                 booking-service  (8082) ----> booking-db
   |                 event-service    (8083) ----> event-db
   |                 payment-service  (8084) ----> payment-db
   |
   +---- routes requests; rejects missing/invalid JWT; forwards the token; sets X-Correlation-Id

booking-service --(REST query)--> event-service
booking-service <--- Kafka (seat-reservation-commands/results, *.DLT) ---> event-service
booking-service <--- Kafka (payment-commands/results, *.DLT) ------------> payment-service
Prometheus (9090) <-------- scrapes /actuator/prometheus -------- gateway and services
```

## Ubiquitous language (glossary)

| Term | Meaning |
|---|---|
| **Event** | Something people buy tickets for (concert, play, match). Owned by event-service. Not to be confused with a Kafka event. |
| **Seat** | One place of an event's seat map with a row, a number and a price. |
| **Organiser** | A user with role ORGANISER who creates and manages their own events. |
| **Booking** | A user's purchase of one or more seats of one event. Aggregate root of booking-service and the saga state. |
| **Booked seat** | One seat inside a booking, with its own status (requested, reserved, confirmed, rejected, released). |
| **Seat status (event-service)** | AVAILABLE → RESERVED (held for a booking) → BOOKED (paid); released back to AVAILABLE. |
| **Saga** | The multi-step purchase across booking, event and payment services, coordinated by booking-service. |
| **Seats pending** | Booking waits until event-service has reserved every seat. |
| **Payment pending** | All seats reserved, booking waits for payment-service. |
| **Confirmed** | Booking status after a successful payment. |
| **Cancelled** | A seat was taken, the payment was declined, or the user cancelled; the seats are released. |
| **Event envelope** | Wrapper of every Kafka message: id, type, time, correlation id (= booking id), payload. |
| **Payment** | A simulated charge for a booking. Owned by payment-service. |
| **Payment token** | Simulated payment method sent with the booking; `tok_declined` is always declined. |
| **Compensation** | Undoing the effect of an earlier step when a later step fails: a failed payment cancels the booking. |
| **Dead-letter topic (DLT)** | Kafka topic `<topic>.DLT` that receives messages a consumer could not process after its retries. |
| **Aggregate** | A consistency boundary changed only through its root, which enforces the invariants. |
| **Bounded context** | A service-owned domain model and vocabulary. |
