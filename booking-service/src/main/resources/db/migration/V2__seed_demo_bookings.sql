-- Demo data: one cancelled (historical) booking for the seed event of event-service ('Sample Event').
-- It is CANCELLED with a RELEASED seat on purpose, so it does not conflict with the seat state in event-service.
-- user_id must be the "sub" claim of the demo user issued by identity-service (agree the value with Kuanysh).
INSERT INTO bookings (id, user_id, event_id, status, total_amount, currency, payment_token, cancel_reason, created_at, version)
VALUES ('33333333-3333-4333-8333-333333333331',
        'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb',
        '11111111-1111-4111-8111-111111111111',
        'CANCELLED', 25.00, 'USD', 'tok_declined', 'PAYMENT_DECLINED: demo seed', now(), 0);

INSERT INTO booked_seats (booking_id, seat_id, seat_number, price_amount, price_currency, status)
VALUES ('33333333-3333-4333-8333-333333333331',
        '22222222-2222-4222-8222-222222222222',
        'A-2', 25.00, 'USD', 'RELEASED');
