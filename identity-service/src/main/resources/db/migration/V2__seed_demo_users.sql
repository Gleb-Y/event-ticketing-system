-- Demo accounts for local runs only (passwords are listed in README).
-- The ids match the seed data of event-service (organiser) and booking-service (user).
INSERT INTO users (id, email, password_hash, full_name, created_at) VALUES
    ('bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb', 'user@demo.kz', '$2y$10$Tu65XJDXKF2kS37RyBUPa.tsV4H0ZwomNB5Ei1BGIA7SygjaCPGl.', 'Demo User', now()),
    ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 'organiser@demo.kz', '$2y$10$inrnuEw3d1Cb/993qK2jfOZiIlapSR6zwkoOlBAHcPmS7jTVJUgB.', 'Demo Organiser', now()),
    ('cccccccc-cccc-4ccc-8ccc-cccccccccccc', 'admin@demo.kz', '$2y$10$gw9Z4j83fIeZdlFn.GHPIeil1SuUgPe5T6xZRPTd9hRzGMrnpJKXS', 'Demo Admin', now());

INSERT INTO user_roles (id, user_id, role) VALUES
    (gen_random_uuid(), 'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb', 'USER'),
    (gen_random_uuid(), 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 'ORGANISER'),
    (gen_random_uuid(), 'cccccccc-cccc-4ccc-8ccc-cccccccccccc', 'ADMIN');
