CREATE TABLE bookings (
    id            UUID           PRIMARY KEY,
    user_id       UUID           NOT NULL,
    event_id      UUID           NOT NULL,
    status        VARCHAR(20)    NOT NULL,
    total_amount  NUMERIC(19, 2) NOT NULL,
    currency      VARCHAR(3)     NOT NULL,
    payment_token VARCHAR(50)    NOT NULL,
    cancel_reason VARCHAR(255),
    created_at    TIMESTAMPTZ    NOT NULL,
    version       BIGINT         NOT NULL
);

CREATE INDEX idx_bookings_user_id ON bookings (user_id);
CREATE INDEX idx_bookings_event_status ON bookings (event_id, status);

CREATE TABLE booked_seats (
    id             BIGSERIAL      PRIMARY KEY,
    booking_id     UUID           NOT NULL REFERENCES bookings (id) ON DELETE CASCADE,
    seat_id        UUID           NOT NULL,
    seat_number    VARCHAR(100)   NOT NULL,
    price_amount   NUMERIC(19, 2) NOT NULL,
    price_currency VARCHAR(3)     NOT NULL,
    status         VARCHAR(20)    NOT NULL,
    CONSTRAINT uq_booked_seats_booking_seat UNIQUE (booking_id, seat_id)
);

CREATE INDEX idx_booked_seats_booking_id ON booked_seats (booking_id);
