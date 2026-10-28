-- Adds the payments table used by the payment module. Safe to run on the existing database:
-- it does not drop or change any other table.
-- Run:  npx wrangler d1 execute roam-rental --remote --file=docs/migrations/001_payments.sql
CREATE TABLE IF NOT EXISTS payments (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,             -- order the card history
    booking_ref  TEXT    NOT NULL REFERENCES bookings (ref),
    kind         TEXT    NOT NULL CHECK (kind IN ('hold', 'release', 'charge')),
    amount       INTEGER NOT NULL CHECK (amount >= 0),          -- cents
    provider_ref TEXT,                                          -- card provider's transaction id
    created_at   TEXT    NOT NULL
) STRICT;

CREATE INDEX IF NOT EXISTS idx_payments_booking ON payments (booking_ref);
