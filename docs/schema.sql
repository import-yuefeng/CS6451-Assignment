-- Roam car rental: database schema (SQLite / Cloudflare D1).
--
-- Only what the two key use cases (reserve a vehicle, close a returned car) and the
-- design patterns need. Anything the services can work out is computed, not stored.
--
-- Conventions
--   money       INTEGER cents, e.g. €325.58 -> 32558. Never REAL.
--   multipliers INTEGER percent, e.g. ×0.90 -> 90.
--   times       TEXT 'YYYY-MM-DDTHH:MM', local time at the pick-up branch.
--   booleans    INTEGER 0 or 1.
--   enums       lowercase TEXT, the same strings the API sends.
--
-- Run:  npx wrangler d1 execute roam-rental --remote --file=docs/schema.sql
-- Running it again drops every table first, so all data is lost.

-- Children before parents, so foreign keys never point at a dropped table.
DROP TABLE IF EXISTS payments;
DROP TABLE IF EXISTS booking_addons;
DROP TABLE IF EXISTS bookings;
DROP TABLE IF EXISTS season_bands;
DROP TABLE IF EXISTS pricing_rules;
DROP TABLE IF EXISTS customers;
DROP TABLE IF EXISTS users;
DROP TABLE IF EXISTS vehicles;
DROP TABLE IF EXISTS addons;
DROP TABLE IF EXISTS protections;
DROP TABLE IF EXISTS vehicle_classes;
DROP TABLE IF EXISTS branches;


-- ─── Catalog ────────────────────────────────────────────────────────────────

-- Shops
CREATE TABLE branches (
    code TEXT PRIMARY KEY CHECK (length(code) = 3),   -- airport code, e.g. 'FRA'
    name TEXT NOT NULL,
    city TEXT NOT NULL
) STRICT;

-- Vehicle Classes
CREATE TABLE vehicle_classes (
    id            TEXT PRIMARY KEY
                  CHECK (id IN ('compact', 'midsize', 'suv', 'premium', 'minivan', 'convertible')),
    name          TEXT    NOT NULL,
    example_model TEXT    NOT NULL,
    image_url     TEXT    NOT NULL,
    seats         INTEGER NOT NULL CHECK (seats > 0),
    bags          INTEGER NOT NULL CHECK (bags >= 0),
    transmission  TEXT    NOT NULL,
    power         TEXT    NOT NULL CHECK (power IN ('gas', 'hybrid', 'electric')),
    efficiency    TEXT    NOT NULL,                   -- display text, e.g. 'Hybrid · 6.0 L/100 km'
    base_per_day  INTEGER NOT NULL CHECK (base_per_day > 0)   -- cents
) STRICT;

-- Protections / Insurance
CREATE TABLE protections (
    id          TEXT PRIMARY KEY,                     -- basic | standard | full
    name        TEXT    NOT NULL,
    description TEXT    NOT NULL,
    per_day     INTEGER NOT NULL CHECK (per_day >= 0) -- cents
) STRICT;

-- Addon services
CREATE TABLE addons (
    id          TEXT PRIMARY KEY,                     -- gps | child_seat | extra_driver
    name        TEXT    NOT NULL,
    description TEXT    NOT NULL,
    per_day     INTEGER NOT NULL CHECK (per_day >= 0) -- cents
) STRICT;


-- ─── Fleet ──────────────────────────────────────────────────────────────────

CREATE TABLE vehicles (
    unit        TEXT PRIMARY KEY,                     -- branch + number, e.g. 'FRA-0142'
    vin         TEXT    NOT NULL UNIQUE CHECK (length(vin) = 17),  -- Vehicle Identification Number
    plate       TEXT    NOT NULL UNIQUE,              -- Licence plate
    class_id    TEXT    NOT NULL REFERENCES vehicle_classes (id),
    branch_code TEXT    NOT NULL REFERENCES branches (code),
    model       TEXT    NOT NULL,
    year        INTEGER NOT NULL CHECK (year BETWEEN 2000 AND 2100),
    -- Only the states the car has on its own. 'reserved' and 'on_rent' come from bookings:
    -- on_rent  = a booking for this unit is 'picked_up'
    -- reserved = a booking for this unit is 'reserved' and picks up today
    status      TEXT    NOT NULL DEFAULT 'available'
                CHECK (status IN ('available', 'maintenance', 'retired')),
    odometer_km INTEGER NOT NULL CHECK (odometer_km >= 0),  -- Odometer reading in km
    home_spot   TEXT    NOT NULL                      -- where it is parked, e.g. 'Lot B · Bay 14'
) STRICT;

-- Search: free cars of a branch.
CREATE INDEX idx_vehicles_branch_status ON vehicles (branch_code, status);


-- ─── People ─────────────────────────────────────────────────────────────────
-- User (abstract) -> Customer, Staff. One row in users for everyone who can sign in;
-- customers adds the columns only customers have.

CREATE TABLE users (
    id            TEXT PRIMARY KEY,
    email         TEXT NOT NULL UNIQUE COLLATE NOCASE, -- unique ignoring case
    password_hash TEXT NOT NULL,                       -- BCrypt, never the password itself
    role          TEXT NOT NULL CHECK (role IN ('customer', 'staff', 'manager')),
    first_name    TEXT NOT NULL,
    last_name     TEXT NOT NULL
) STRICT;

-- The columns the four eligibility checks read: age, licence, history, payment.
CREATE TABLE customers (
    user_id        TEXT PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    tier           TEXT    NOT NULL DEFAULT 'blue' CHECK (tier IN ('blue', 'silver', 'gold')),
    date_of_birth  TEXT    NOT NULL,                  -- YYYY-MM-DD
    phone          TEXT    NOT NULL,
    license_number TEXT    NOT NULL,
    license_expiry TEXT    NOT NULL,                  -- YYYY-MM
    card_on_file   INTEGER NOT NULL DEFAULT 0 CHECK (card_on_file IN (0, 1)), -- can take the €300 hold
    blocked        INTEGER NOT NULL DEFAULT 0 CHECK (blocked IN (0, 1)),
    block_reason   TEXT,
    CHECK (blocked = 0 OR block_reason IS NOT NULL)   -- a block always says why
) STRICT;


-- ─── Pricing ────────────────────────────────────────────────────────────────
-- The rules themselves (Strategy classes) live in code; name, kind and summary come
-- from the class with the same id. The table keeps what staff can change.

CREATE TABLE pricing_rules (
    id       TEXT PRIMARY KEY,                        -- base | season | length | loyalty | young | oneway | addons | tax
    position INTEGER NOT NULL UNIQUE,                 -- order in the pipe, 1 runs first
    enabled  INTEGER NOT NULL DEFAULT 1 CHECK (enabled IN (0, 1))
) STRICT;

CREATE TABLE season_bands (
    id             TEXT PRIMARY KEY,
    name           TEXT    NOT NULL,
    start_md       TEXT    NOT NULL CHECK (start_md GLOB '[01][0-9]-[0-3][0-9]'), -- MM-DD
    end_md         TEXT    NOT NULL CHECK (end_md   GLOB '[01][0-9]-[0-3][0-9]'), -- may wrap the new year
    multiplier_pct INTEGER NOT NULL CHECK (multiplier_pct > 0)                     -- 90 means ×0.90
) STRICT;


-- ─── Bookings ───────────────────────────────────────────────────────────────
-- A booking keeps every input to the price plus the total it was charged.
-- The breakdown is recomputed by running the pricing rules on those inputs.

CREATE TABLE bookings (
    ref            TEXT PRIMARY KEY,                  -- e.g. 'RM-48213'
    customer_id    TEXT    NOT NULL REFERENCES customers (user_id),
    class_id       TEXT    NOT NULL REFERENCES vehicle_classes (id),
    unit           TEXT    NOT NULL REFERENCES vehicles (unit),  -- assigned when reserving
    pickup_branch  TEXT    NOT NULL REFERENCES branches (code),
    dropoff_branch TEXT    NOT NULL REFERENCES branches (code),
    pickup_at      TEXT    NOT NULL,
    return_at      TEXT    NOT NULL,
    protection_id  TEXT    NOT NULL REFERENCES protections (id),
    status         TEXT    NOT NULL DEFAULT 'reserved'
                   CHECK (status IN ('reserved', 'picked_up', 'returned', 'closed', 'cancelled')),
    total          INTEGER NOT NULL CHECK (total >= 0),            -- cents, server-priced
    returned_at    TEXT,                              -- set when the car comes back
    extra_charge   INTEGER CHECK (extra_charge >= 0), -- cents: late, fuel, damage; set when closed
    CHECK (return_at > pickup_at)
) STRICT;

-- Double-booking check: "does this unit have a live booking in that window?"
CREATE INDEX idx_bookings_unit_dates ON bookings (unit, pickup_at, return_at);

-- Which add-ons a booking has (many-to-many).
CREATE TABLE booking_addons (
    booking_ref TEXT NOT NULL REFERENCES bookings (ref) ON DELETE CASCADE,
    addon_id    TEXT NOT NULL REFERENCES addons (id),
    PRIMARY KEY (booking_ref, addon_id)
) STRICT;


-- ─── Payments ───────────────────────────────────────────────────────────────
-- Every approved hold, charge and release on the customer's card (payment/PaymentService).
-- Existing databases: run docs/migrations/001_payments.sql instead of this whole file.

CREATE TABLE payments (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    booking_ref  TEXT    NOT NULL REFERENCES bookings (ref),
    kind         TEXT    NOT NULL CHECK (kind IN ('hold', 'release', 'charge')),
    amount       INTEGER NOT NULL CHECK (amount >= 0),          -- cents
    provider_ref TEXT,                                          -- card provider's transaction id
    created_at   TEXT    NOT NULL
) STRICT;

CREATE INDEX idx_payments_booking ON payments (booking_ref);
