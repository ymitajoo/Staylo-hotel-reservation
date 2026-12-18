PRAGMA foreign_keys = ON;

CREATE TABLE IF NOT EXISTS guests (
    id    INTEGER PRIMARY KEY AUTOINCREMENT,
    name  TEXT NOT NULL,
    email TEXT NOT NULL UNIQUE,
    phone TEXT NOT NULL DEFAULT '',
    password_hash TEXT NOT NULL DEFAULT '',
    role  TEXT NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'ADMIN'))
);

CREATE TABLE IF NOT EXISTS room_types (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    name       TEXT NOT NULL UNIQUE,
    base_price NUMERIC NOT NULL CHECK (base_price >= 0),
    capacity   INTEGER NOT NULL CHECK (capacity > 0)
);

CREATE TABLE IF NOT EXISTS rooms (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    number       INTEGER NOT NULL UNIQUE,
    room_type_id INTEGER NOT NULL REFERENCES room_types (id)
);

CREATE TABLE IF NOT EXISTS services (
    id      INTEGER PRIMARY KEY AUTOINCREMENT,
    name    TEXT NOT NULL UNIQUE,
    price   NUMERIC NOT NULL CHECK (price >= 0),
    billing TEXT NOT NULL CHECK (billing IN ('PER_STAY', 'PER_NIGHT'))
);

CREATE TABLE IF NOT EXISTS reservations (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    guest_id    INTEGER NOT NULL REFERENCES guests (id),
    room_id     INTEGER NOT NULL REFERENCES rooms (id),
    check_in    TEXT NOT NULL,
    check_out   TEXT NOT NULL,
    status      TEXT NOT NULL,
    total_price NUMERIC NOT NULL,
    CHECK (check_out > check_in)
);

CREATE TABLE IF NOT EXISTS reservation_services (
    reservation_id INTEGER NOT NULL REFERENCES reservations (id) ON DELETE CASCADE,
    service_id     INTEGER NOT NULL REFERENCES services (id),
    PRIMARY KEY (reservation_id, service_id)
);

INSERT OR IGNORE INTO services (name, price, billing) VALUES
    ('Breakfast', 15, 'PER_NIGHT'),
    ('Airport transfer', 30, 'PER_STAY'),
    ('SPA', 60, 'PER_STAY');

-- Guest feedback and demo payment records
CREATE TABLE IF NOT EXISTS reviews (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    reservation_id INTEGER NOT NULL UNIQUE REFERENCES reservations(id) ON DELETE CASCADE,
    guest_id INTEGER NOT NULL REFERENCES guests(id),
    rating INTEGER NOT NULL CHECK(rating BETWEEN 1 AND 5),
    comment TEXT NOT NULL,
    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS payments (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    reservation_id INTEGER NOT NULL UNIQUE REFERENCES reservations(id) ON DELETE CASCADE,
    guest_id INTEGER NOT NULL REFERENCES guests(id),
    status TEXT NOT NULL CHECK(status IN ('PAID','NOT PAID')),
    method TEXT NOT NULL,
    paid_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
