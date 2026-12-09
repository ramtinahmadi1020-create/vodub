CREATE TABLE IF NOT EXISTS android_oauth (state_hash TEXT PRIMARY KEY, challenge TEXT NOT NULL, expires INTEGER NOT NULL);
CREATE TABLE IF NOT EXISTS android_codes (code_hash TEXT PRIMARY KEY, challenge TEXT NOT NULL, google_sub TEXT NOT NULL REFERENCES accounts(google_sub), expires INTEGER NOT NULL);
