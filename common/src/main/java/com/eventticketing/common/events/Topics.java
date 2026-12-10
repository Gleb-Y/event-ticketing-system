package com.eventticketing.common.events;

/**
 * Kafka topics of the ticket purchase saga. Every message is an {@link EventEnvelope} serialized as a JSON string.
 * <ul>
 *   <li>Seat topics use the seat id as the message key: all commands for one seat
 *       (reserve → confirm/release) stay in one partition and are processed in order.</li>
 *   <li>Payment topics use the booking id as the key.</li>
 * </ul>
 */
public final class Topics {

    /** booking → event-service: SeatReservationRequested, SeatBookingConfirmed, SeatReleaseRequested. */
    public static final String SEAT_RESERVATION_COMMANDS = "seat-reservation-commands";
    /** event-service → booking: SeatReserved, SeatReservationRejected. */
    public static final String SEAT_RESERVATION_RESULTS = "seat-reservation-results";
    /** booking → payment-service: PaymentRequested. */
    public static final String PAYMENT_COMMANDS = "payment-commands";
    /** payment-service → booking: PaymentSucceeded, PaymentDeclined. */
    public static final String PAYMENT_RESULTS = "payment-results";

    /** Dead-letter topic of X is X + ".DLT". */
    public static final String DLT_SUFFIX = ".DLT";

    private Topics() {
    }
}
