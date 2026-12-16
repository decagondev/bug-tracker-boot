-- A guard for batches (W16.S2): a statement in a D1 batch inserts 1 here for each version still as read, or 0
-- for one that changed since, which the CHECK refuses, rolling the whole batch back (DEV-036: all or nothing).
-- The batch deletes its rows before it ends, so the table is always empty.
CREATE TABLE batch_guard (
    ok INTEGER NOT NULL CHECK (ok = 1)
);
