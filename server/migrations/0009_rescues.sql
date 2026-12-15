-- A stuck phone's request for the developer to end its lock. The code is mailed; the release is the developer's.
CREATE TABLE rescues (
  code        TEXT PRIMARY KEY,
  user_id     TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  created_at  INTEGER NOT NULL,
  released_at INTEGER
);
CREATE INDEX rescues_user ON rescues(user_id);
