CREATE TABLE users (
    id            uuid         PRIMARY KEY,
    email         varchar(254) NOT NULL UNIQUE,
    password_hash varchar(100) NOT NULL,
    full_name     varchar(120) NOT NULL,
    created_at    timestamptz  NOT NULL
);

CREATE TABLE user_roles (
    id      uuid        PRIMARY KEY,
    user_id uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    role    varchar(20) NOT NULL CHECK (role IN ('USER', 'ORGANISER', 'ADMIN')),
    UNIQUE (user_id, role)
);
