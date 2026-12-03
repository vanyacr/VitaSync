-- Room database v2. Versions 1 and 2 store the same columns.
-- Migration 1 -> 2 creates the composite index without rewriting existing rows.
CREATE TABLE IF NOT EXISTS entries (
    id TEXT NOT NULL PRIMARY KEY,
    day INTEGER NOT NULL,
    kind TEXT NOT NULL,
    created INTEGER NOT NULL,
    payload BLOB NOT NULL
);

CREATE INDEX IF NOT EXISTS index_entries_day_kind ON entries(day, kind);
