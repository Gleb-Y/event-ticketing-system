# ADR-003: Orchestrated saga and Kafka event contracts

- Status: Accepted
- Decision owner: Aset (integration lead); seat contracts designed together with Gleb (event-service)

## Context

Buying tickets changes state in three services: seats in event-service, the booking in booking-service and the
payment in payment-service. There is no distributed transaction, so a failure in a later step must be undone by
compensating actions. Messages of one seat and of one booking must be processed in order, a redelivered message
must be harmless, and a message that cannot be processed must not block the consumer.

## Decision

- **Orchestration, not choreography.** booking-service is the orchestrator: the `Booking` aggregate holds the saga
  state (`SEATS_PENDING → PAYMENT_PENDING → CONFIRMED | CANCELLED`) and decides the next step. event-service and
  payment-service only execute commands and report results. The whole flow can be read in one class.
- **Contracts in `common`.** `EventEnvelope<T>` (`messageId`, `eventType`, `occurredAt`, `correlationId`,
  `payload`) plus payload records; topic names in `Topics`, type names in `EventTypes`. Messages are JSON strings,
  `correlationId` = booking id.
- **Four topics, commands and results separated:** `seat-reservation-commands`, `seat-reservation-results`,
  `payment-commands`, `payment-results` (3 partitions each, declared by booking-service with their DLTs).
- **Keys:** seat id for seat topics (reserve → confirm/release of one seat stay ordered), booking id for payment topics.
- **Publish after commit.** booking-service collects outgoing commands during the transaction and sends them from a
  `@TransactionalEventListener(phase = AFTER_COMMIT)`; no command is sent for a change that was rolled back.
- **Idempotency.** Every saga method ignores a message for a step that already happened.
- **Compensation.** Rejected seat → booking cancelled, other reserved seats released. Declined payment → booking
  cancelled, seats released. A seat reserved after cancellation → released at once.
- **Retries and DLT.** `DefaultErrorHandler` with 3 retries 1 s apart, then `DeadLetterPublishingRecoverer` to
  `<topic>.DLT`. `IllegalArgumentException` (malformed message), `BusinessRuleException` and `NotFoundException`
  are not retried.

## Alternatives considered

- *Choreography* (each service reacts to the others' events without a coordinator): fewer messages, but the flow
  is spread over three services and the compensation logic is hard to follow and demo.
- *Seats locked in booking-service's database:* simpler, but seats belong to event-service's bounded context.

## Consequences

- Changing a record in `common/events` is a breaking change for every service.
- Known gap: if Kafka is down right after the commit, the commands are lost and the booking stays pending.
  A transactional outbox (bonus item) would close it.
