CREATE TABLE IF NOT EXISTS received_messages (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    raw_message TEXT NOT NULL,
    tx_type TEXT,
    tx_id TEXT,
    amount NUMERIC,
    currency TEXT,
    received_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_received_messages_tx_type
    ON received_messages (tx_type);

CREATE INDEX IF NOT EXISTS idx_received_messages_received_at
    ON received_messages (received_at);