-- Computers linked to a user, so a browser extension can close the phone's blocked sites while
-- the phone is locked in. A computer has its own token: it can read the lock state and the site
-- list, nothing else.
CREATE TABLE computers (
  id           TEXT PRIMARY KEY,
  user_id      TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  token_hash   TEXT NOT NULL UNIQUE,
  name         TEXT NOT NULL,
  forced       INTEGER NOT NULL DEFAULT 0,
  created_at   INTEGER NOT NULL,
  last_seen_at INTEGER NOT NULL,
  asleep_at    INTEGER,
  removed_at   INTEGER,
  bye_hash     TEXT NOT NULL
);
CREATE INDEX computers_user ON computers(user_id);

-- One unused link code per user at most; a new one replaces it.
CREATE TABLE link_codes (
  user_id    TEXT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
  code_hash  TEXT NOT NULL UNIQUE,
  expires_at INTEGER NOT NULL
);

-- The phone's lock state for its computers. Kept apart from the friends tables: it is sent
-- whatever the user shares with groups, and only while a computer is linked.
CREATE TABLE desktop (
  user_id            TEXT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
  active             INTEGER NOT NULL,
  session_started_at INTEGER,
  bypass_ends_at     INTEGER,
  apps               TEXT NOT NULL,
  synced_at          INTEGER NOT NULL
);

-- Sites added on a computer, shared by all of the user's computers.
CREATE TABLE extra_sites (
  user_id  TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  domain   TEXT NOT NULL,
  added_at INTEGER NOT NULL,
  PRIMARY KEY (user_id, domain)
);
