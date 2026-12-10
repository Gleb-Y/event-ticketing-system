package com.eventticketing.common.events;

/** Values of {@link EventEnvelope#eventType()}; equal to the simple name of the payload record. */
public final class EventTypes {

    public static final String SEAT_RESERVATION_REQUESTED = "SeatReservationRequested";
    public static final String SEAT_RESERVED = "SeatReserved";
    public static final String SEAT_RESERVATION_REJECTED = "SeatReservationRejected";
    public static final String SEAT_BOOKING_CONFIRMED = "SeatBookingConfirmed";
    public static final String SEAT_RELEASE_REQUESTED = "SeatReleaseRequested";
    public static final String PAYMENT_REQUESTED = "PaymentRequested";
    public static final String PAYMENT_SUCCEEDED = "PaymentSucceeded";
    public static final String PAYMENT_DECLINED = "PaymentDeclined";

    private EventTypes() {
    }
}
