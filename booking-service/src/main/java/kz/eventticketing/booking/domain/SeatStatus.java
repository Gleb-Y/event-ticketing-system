package kz.eventticketing.booking.domain;

/** Status of one seat as booking-service knows it (event-service keeps the authoritative seat state). */
public enum SeatStatus {
    /** Reservation requested from event-service, no answer yet. */
    REQUESTED,
    /** event-service reserved the seat for this booking. */
    RESERVED,
    /** event-service refused: the seat is already taken. */
    REJECTED,
    /** Booking paid: the seat is booked for good. */
    CONFIRMED,
    /** Released back to event-service (compensation or cancellation). */
    RELEASED
}
