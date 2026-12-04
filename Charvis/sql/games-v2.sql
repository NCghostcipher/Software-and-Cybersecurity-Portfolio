CREATE TABLE IF NOT EXISTS board_games (
    id TEXT PRIMARY KEY, kind TEXT NOT NULL, host TEXT NOT NULL REFERENCES users(id),
    guest TEXT NOT NULL REFERENCES users(id), state TEXT NOT NULL, position TEXT NOT NULL,
    revision INTEGER NOT NULL DEFAULT 0, minutes INTEGER NOT NULL,
    deadline BIGINT NOT NULL DEFAULT 0, updated BIGINT NOT NULL, nonce TEXT NOT NULL,
    UNIQUE(host, nonce), CHECK(host <> guest)
);
CREATE INDEX IF NOT EXISTS board_host ON board_games(host,updated);
CREATE INDEX IF NOT EXISTS board_guest ON board_games(guest,updated);
CREATE INDEX IF NOT EXISTS board_clock ON board_games(state,deadline);
CREATE TABLE IF NOT EXISTS board_actions (
    game_id TEXT NOT NULL REFERENCES board_games(id), actor TEXT NOT NULL REFERENCES users(id),
    nonce TEXT NOT NULL, payload TEXT NOT NULL, PRIMARY KEY(game_id,actor,nonce)
);
CREATE INDEX IF NOT EXISTS chat_ink ON messages(conversation_id,kind,sequence);
INSERT INTO charvis_migrations(version) VALUES(2) ON CONFLICT DO NOTHING;
