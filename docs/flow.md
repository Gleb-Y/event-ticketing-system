# Business-process flow: buying tickets (saga)

Three services take part: **booking-service** (orchestrator, owns the saga state), **event-service** (owns the seats),
**payment-service** (charges the user). booking-service also makes one synchronous REST query to event-service.

## Topics, keys and messages

Every message is an `EventEnvelope` (`messageId`, `eventType`, `occurredAt`, `correlationId`, `payload`) serialized
as a JSON string. `correlationId` = booking id (the saga id). Records live in `common/.../events`.

| Topic | Key | eventType | From → To |
|---|---|---|---|
| `seat-reservation-commands` | seatId | `SeatReservationRequested`, `SeatBookingConfirmed`, `SeatReleaseRequested` | booking → event |
| `seat-reservation-results` | seatId | `SeatReserved`, `SeatReservationRejected` | event → booking |
| `payment-commands` | bookingId | `PaymentRequested` | booking → payment |
| `payment-results` | bookingId | `PaymentSucceeded`, `PaymentDeclined` | payment → booking |

Why these keys: Kafka keeps order only inside one partition. All commands for one seat (reserve → confirm/release)
share the seat id as key, so event-service can never receive "release" before "reserve". Payment messages of one
booking share the booking id.

Dead-letter topics: `<topic>.DLT`. Retry policy in booking-service: 3 retries 1 s apart, then the DLT; malformed
messages and business errors go to the DLT without retries. All 8 topics are declared by booking-service with 3
partitions each.

## Booking states

```text
SEATS_PENDING ──all seats reserved──► PAYMENT_PENDING ──payment succeeded──► CONFIRMED
      │                                      │                                   │
 a seat rejected                      payment declined                    cancelled by user
      ▼                                      ▼                                   ▼
  CANCELLED ◄────────────────────────────────┴───────────────────────────────────┘
```

## Success path

```mermaid
sequenceDiagram
    actor U as User
    participant G as Gateway
    participant B as booking-service
    participant E as event-service
    participant P as payment-service

    U->>G: POST /api/v1/bookings (JWT)
    G->>B: forward + JWT
    B->>E: GET /api/v1/events/{id}/seats (timeouts + circuit breaker)
    E-->>B: seats, prices, status
    B->>B: Booking SEATS_PENDING
    B-->>U: 201 Created + Location
    B-)E: SeatReservationRequested (per seat)
    E->>E: seat AVAILABLE → RESERVED
    E-)B: SeatReserved (per seat)
    B->>B: all reserved → PAYMENT_PENDING
    B-)P: PaymentRequested (amount, paymentToken)
    P-)B: PaymentSucceeded
    B->>B: CONFIRMED
    B-)E: SeatBookingConfirmed (per seat)
    E->>E: seat RESERVED → BOOKED
```

## Failure path 1: payment declined (demo trigger `"paymentToken": "tok_declined"`)

```mermaid
sequenceDiagram
    participant B as booking-service
    participant E as event-service
    participant P as payment-service

    B-)E: SeatReservationRequested
    E-)B: SeatReserved
    B-)P: PaymentRequested (tok_declined)
    P-)B: PaymentDeclined
    B->>B: compensation: CANCELLED
    B-)E: SeatReleaseRequested (per reserved seat)
    E->>E: seat RESERVED → AVAILABLE
```

## Failure path 2: a seat is already taken

Two users booked the same seat at the same moment; both passed the quick REST check, but event-service reserves a
seat only if it is `AVAILABLE` (with `@Version` on the seat), so one of them gets `SeatReservationRejected`.
booking-service cancels that booking and sends `SeatReleaseRequested` for its other seats that were already reserved.
A seat that is reserved *after* the booking was cancelled is released immediately.

## Circuit breaker on the synchronous query

Connect timeout 2 s, read timeout 3 s. After 50 % failures in the last 10 calls (at least 5) the circuit opens for
10 s; meanwhile the fallback answers **503 "Event service is temporarily unavailable"** without calling event-service.
Then the circuit goes half-open (2 trial calls) and closes again when event-service answers.
