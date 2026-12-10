# ADR-004: Preventing double booking

- Status: Accepted
- Decision owners: Aset (booking-service), Gleb (event-service)

## Context

Two users may try to buy the same seat at the same moment. The assignment requires optimistic locking on the core
aggregate to prevent double booking.

## Decision

- **The seat is the unit of contention, and event-service owns it.** A seat moves AVAILABLE → RESERVED only if it is
  AVAILABLE, and `Seat` has a `@Version` column. Two concurrent reservations of one seat cannot both commit; the
  loser gets `SeatReservationRejected`, and booking-service cancels that booking (compensation).
- **Reservation commands of one seat are serialized by Kafka:** the seat id is the message key, so all commands for
  that seat are in one partition and processed one after another.
- **The Booking aggregate has `@Version` too.** Two concurrent changes of one booking (for example a payment result
  and a user cancellation) cannot both win; the loser is retried (Kafka) or gets 409 (HTTP).
- **Fast check before the saga.** booking-service rejects with 409 a seat that event-service already reports as not
  available, so most conflicts never start a saga.

## Alternatives considered

- *Unique index on seats in booking-service's database:* would duplicate seat ownership in the wrong bounded context.
- *Pessimistic lock (`SELECT ... FOR UPDATE`):* holds row locks and is not needed with keyed, ordered commands.

## Consequences

Correctness under concurrency is guaranteed by optimistic locking in the owner of each piece of data; booking-service
only has to compensate.
