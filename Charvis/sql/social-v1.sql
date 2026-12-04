CREATE TABLE IF NOT EXISTS charvis_migrations (
    version INTEGER PRIMARY KEY
);

CREATE TABLE IF NOT EXISTS streaks (
    conversation_id TEXT PRIMARY KEY REFERENCES conversations(id),
    inviter TEXT NOT NULL REFERENCES users(id),
    status TEXT NOT NULL,
    accepted BIGINT NOT NULL DEFAULT 0,
    last_day BIGINT NOT NULL DEFAULT -1,
    days INTEGER NOT NULL DEFAULT 0,
    best INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS streak_activity (
    conversation_id TEXT NOT NULL REFERENCES streaks(conversation_id),
    day BIGINT NOT NULL,
    user_id TEXT NOT NULL REFERENCES users(id),
    PRIMARY KEY(conversation_id,day,user_id)
);

CREATE TABLE IF NOT EXISTS streak_walls (
    conversation_id TEXT NOT NULL REFERENCES streaks(conversation_id),
    user_id TEXT NOT NULL REFERENCES users(id),
    tier INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY(conversation_id,user_id)
);

CREATE TABLE IF NOT EXISTS age_gates (
    user_id TEXT PRIMARY KEY REFERENCES users(id),
    eligible_day BIGINT NOT NULL,
    verified INTEGER NOT NULL DEFAULT 0,
    locked INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS coin_wallets (
    user_id TEXT PRIMARY KEY REFERENCES users(id),
    balance BIGINT NOT NULL CHECK(balance>=0)
);

CREATE TABLE IF NOT EXISTS coin_ledger (
    user_id TEXT NOT NULL REFERENCES users(id),
    reference TEXT NOT NULL,
    action TEXT NOT NULL,
    delta INTEGER NOT NULL,
    created BIGINT NOT NULL,
    PRIMARY KEY(user_id,reference,action)
);

CREATE TABLE IF NOT EXISTS coin_tables (
    id TEXT PRIMARY KEY,
    host TEXT NOT NULL REFERENCES users(id),
    guest TEXT,
    stake INTEGER NOT NULL CHECK(stake BETWEEN 1 AND 25),
    side TEXT NOT NULL,
    state TEXT NOT NULL,
    result TEXT,
    winner TEXT,
    created BIGINT NOT NULL,
    nonce TEXT NOT NULL,
    UNIQUE(host,nonce)
);

CREATE INDEX IF NOT EXISTS coin_guest ON coin_tables(guest,created);
CREATE TABLE IF NOT EXISTS table_chat (
    id TEXT PRIMARY KEY,
    table_id TEXT NOT NULL REFERENCES coin_tables(id),
    author TEXT NOT NULL REFERENCES users(id),
    body TEXT NOT NULL,
    created BIGINT NOT NULL,
    nonce TEXT NOT NULL,
    UNIQUE(table_id,author,nonce)
);

CREATE INDEX IF NOT EXISTS table_chat_time ON table_chat(table_id,created);
CREATE TABLE IF NOT EXISTS social_follows (
    follower TEXT NOT NULL REFERENCES users(id),
    followee TEXT NOT NULL REFERENCES users(id),
    PRIMARY KEY(follower,followee),
    CHECK(follower<>followee)
);

CREATE INDEX IF NOT EXISTS follows_by_target ON social_follows(followee);
CREATE TABLE IF NOT EXISTS social_interests (
    user_id TEXT NOT NULL REFERENCES users(id),
    tag TEXT NOT NULL,
    PRIMARY KEY(user_id,tag)
);

CREATE TABLE IF NOT EXISTS social_posts (
    id TEXT PRIMARY KEY,
    author TEXT NOT NULL REFERENCES users(id),
    kind TEXT NOT NULL,
    caption TEXT NOT NULL,
    alternative TEXT NOT NULL,
    captions TEXT NOT NULL,
    silent INTEGER NOT NULL,
    mime TEXT NOT NULL,
    size_bytes BIGINT NOT NULL DEFAULT 0,
    published INTEGER NOT NULL DEFAULT 0,
    created BIGINT NOT NULL,
    nonce TEXT NOT NULL,
    UNIQUE(author,nonce)
);

CREATE INDEX IF NOT EXISTS social_feed ON social_posts(published,kind,created,id);
CREATE INDEX IF NOT EXISTS social_by_author ON social_posts(author,published,created,id);
CREATE TABLE IF NOT EXISTS social_likes (
    post_id TEXT NOT NULL REFERENCES social_posts(id),
    user_id TEXT NOT NULL REFERENCES users(id),
    PRIMARY KEY(post_id,user_id)
);

CREATE TABLE IF NOT EXISTS social_comments (
    id TEXT PRIMARY KEY,
    post_id TEXT NOT NULL REFERENCES social_posts(id),
    author TEXT NOT NULL REFERENCES users(id),
    body TEXT NOT NULL,
    created BIGINT NOT NULL,
    nonce TEXT NOT NULL,
    UNIQUE(post_id,author,nonce)
);

CREATE INDEX IF NOT EXISTS comments_by_post ON social_comments(post_id,created);
CREATE TABLE IF NOT EXISTS soundboard_effects (
    id TEXT PRIMARY KEY,
    label TEXT NOT NULL
);

INSERT INTO soundboard_effects(id,label) VALUES ('chime','Campanello'),('orbit','Orbita'),('echo','Eco') ON CONFLICT DO NOTHING;
INSERT INTO charvis_migrations(version) VALUES(1) ON CONFLICT DO NOTHING;
