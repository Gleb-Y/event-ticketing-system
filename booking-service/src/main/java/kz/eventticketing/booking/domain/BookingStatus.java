package kz.eventticketing.booking.domain;

/**
 * Saga states of a booking.
 * <pre>
 * SEATS_PENDING ──all seats reserved──► PAYMENT_PENDING ──payment succeeded──► CONFIRMED
 *       │                                     │                                  │
 *  a seat rejected                     payment declined                   cancelled by user
 *       ▼                                     ▼                                  ▼
 *   CANCELLED ◄───────────────────────────────┴──────────────────────────────────┘
 * </pre>
 */
public enum BookingStatus {
    /** Waiting for event-service to reserve every seat. */
    SEATS_PENDING,
    /** All seats reserved, waiting for payment-service. */
    PAYMENT_PENDING,
    /** Paid; seats are booked. */
    CONFIRMED,
    /** A seat was not available, the payment was declined, or the user cancelled. */
    CANCELLED
}
