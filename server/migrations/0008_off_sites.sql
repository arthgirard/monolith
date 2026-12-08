-- Phone sites turned off on the computers: the account's list, frozen while locked in.
CREATE TABLE off_sites (
  user_id  TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  domain   TEXT NOT NULL,
  added_at INTEGER NOT NULL,
  PRIMARY KEY (user_id, domain)
);
