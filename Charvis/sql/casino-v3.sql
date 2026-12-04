-- Single-round, server-authoritative virtual-coin casino tables.
CREATE TABLE IF NOT EXISTS casino_tables (
 id TEXT PRIMARY KEY,
 kind TEXT NOT NULL,
 host TEXT NOT NULL REFERENCES users(id),
 guest TEXT NOT NULL DEFAULT '',
 stake INTEGER NOT NULL,
 state TEXT NOT NULL,
 host_bet TEXT NOT NULL DEFAULT '',
 guest_bet TEXT NOT NULL DEFAULT '',
 host_cards TEXT NOT NULL DEFAULT '[]',
 guest_cards TEXT NOT NULL DEFAULT '[]',
 dealer_cards TEXT NOT NULL DEFAULT '[]',
 deck TEXT NOT NULL DEFAULT '[]',
 host_done INTEGER NOT NULL DEFAULT 0,
 guest_done INTEGER NOT NULL DEFAULT 0,
 result INTEGER NOT NULL DEFAULT -1,
 result_note TEXT NOT NULL DEFAULT '',
 created BIGINT NOT NULL,
 nonce TEXT NOT NULL,
 UNIQUE(host,nonce)
);
CREATE INDEX IF NOT EXISTS casino_by_host ON casino_tables(host,created);
CREATE INDEX IF NOT EXISTS casino_by_guest ON casino_tables(guest,created);
INSERT INTO charvis_migrations(version) VALUES(3) ON CONFLICT DO NOTHING;
