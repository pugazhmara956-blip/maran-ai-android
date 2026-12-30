-- KURAMA database schema (SQLite now; SQLCipher or PostgreSQL later).
-- Values are Fernet-encrypted by the application before they are written.

-- L2 long-term memory: user-approved items only.
CREATE TABLE IF NOT EXISTS long_term (
    key             TEXT PRIMARY KEY,
    value           BLOB NOT NULL,
    source          TEXT NOT NULL,
    sensitivity     TEXT NOT NULL CHECK (sensitivity IN ('personal', 'sensitive')),
    created_at      REAL NOT NULL,
    updated_at      REAL NOT NULL,
    retention_until REAL NOT NULL
);

-- L3 knowledge documents, keyword-searchable until a vector index is added.
CREATE TABLE IF NOT EXISTS documents (
    doc_id     TEXT PRIMARY KEY,
    title      TEXT NOT NULL,
    body       BLOB NOT NULL,
    created_at REAL NOT NULL DEFAULT (strftime('%s', 'now'))
);
