INSERT INTO events (id, organizer_id, title, description, starts_at, venue, status)
VALUES (
    '11111111-1111-4111-8111-111111111111',
    'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',
    'Sample Event',
    'Seed event for local development',
    '2030-01-01T18:00:00Z',
    'Main Hall',
    'PUBLISHED'
);

INSERT INTO seats (id, event_id, seat_number, price_amount, price_currency, status)
VALUES
    ('22222222-2222-4222-8222-222222222221', '11111111-1111-4111-8111-111111111111', 'A-1', 25.00, 'USD', 'AVAILABLE'),
    ('22222222-2222-4222-8222-222222222222', '11111111-1111-4111-8111-111111111111', 'A-2', 25.00, 'USD', 'AVAILABLE');
