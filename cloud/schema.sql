CREATE TABLE IF NOT EXISTS accounts (google_sub TEXT PRIMARY KEY, created INTEGER NOT NULL);
CREATE TABLE IF NOT EXISTS oauth_attempts (state_hash TEXT PRIMARY KEY, nonce TEXT NOT NULL, verifier TEXT NOT NULL, expires INTEGER NOT NULL);
CREATE INDEX IF NOT EXISTS oauth_expiration ON oauth_attempts(expires);
CREATE TABLE IF NOT EXISTS sessions (session_hash TEXT PRIMARY KEY, google_sub TEXT NOT NULL REFERENCES accounts(google_sub), expires INTEGER NOT NULL);
CREATE INDEX IF NOT EXISTS session_expiration ON sessions(expires);
