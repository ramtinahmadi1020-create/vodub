CREATE TABLE IF NOT EXISTS voice_entitlements (
  google_sub TEXT NOT NULL REFERENCES accounts(google_sub),
  sku TEXT NOT NULL,
  granted INTEGER NOT NULL,
  PRIMARY KEY (google_sub, sku)
);
