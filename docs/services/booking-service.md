# Booking service

**Owner:** Aset  
**Context:** Bookings and the ticket purchase saga (orchestrator).

Cross-cutting responsibility: Kafka topics and event contracts, the business flow and its compensation,
dead-letter handling. See [flow.md](../flow.md).

## Model

- `Booking` (aggregate root, `@Version`): user, event, total (`Money`), payment token, status
  `SEATS_PENDING → PAYMENT_PENDING → CONFIRMED | CANCELLED`.
- `BookedSeat` (1 booking → N seats): seat id, number, price, status
  `REQUESTED → RESERVED → CONFIRMED`, or `REJECTED` / `RELEASED`.
- Every saga step is a method of `Booking` that returns which seats to confirm or release.

## Business rules (domain layer, covered by `BookingTest`)

- 1 to `booking.max-seats-per-booking` (6) seats, no duplicates.
- Payment is requested only when every seat is reserved.
- One rejected seat cancels the whole booking and releases the seats already reserved.
- A declined payment cancels the booking and releases its seats.
- A user can cancel only a confirmed booking; saga messages are idempotent.
- Ownership: a USER sees and cancels only their own bookings; ADMIN sees all.

## Endpoints (`/api/v1/bookings`)

| Method | Path | Role | Result |
|---|---|---|---|
| POST | `/` | USER | 201 + Location, status SEATS_PENDING |
| GET | `/{id}` | owner or ADMIN | 200 / 403 / 404 |
| GET | `/{id}/seats` | owner or ADMIN | seats with their saga status |
| GET | `/my?page&size` | USER | paged own bookings |
| GET | `/?status&eventId&page&size` | ADMIN | paged, filtered search |
| POST | `/{id}/cancel` | owner or ADMIN | 204 (confirmed bookings only) |

## Dependencies

- REST: `GET {event-service}/api/v1/events/{eventId}/seats` → `[{id, seatNumber, price: {amount, currency}, status}]`.
- Kafka: see the topic table in [flow.md](../flow.md).

## Metrics

`bookings_created_total`, `bookings_confirmed_total`, `bookings_cancelled_total`.
