CREATE TABLE IF NOT EXISTS series (id INTEGER PRIMARY KEY, name TEXT NOT NULL COLLATE NOCASE UNIQUE);
CREATE TABLE IF NOT EXISTS episodes (id INTEGER PRIMARY KEY AUTOINCREMENT, series_id INTEGER NOT NULL REFERENCES series(id), episode INTEGER NOT NULL CHECK(episode>0), title TEXT NOT NULL, genre TEXT NOT NULL, summary TEXT NOT NULL, cover TEXT NOT NULL, media TEXT NOT NULL, UNIQUE(series_id,episode));
CREATE TABLE IF NOT EXISTS entitlements (google_sub TEXT PRIMARY KEY REFERENCES accounts(google_sub), expires INTEGER NOT NULL);
CREATE TABLE IF NOT EXISTS coupon_claims (code_hash TEXT NOT NULL, google_sub TEXT NOT NULL REFERENCES accounts(google_sub), sku TEXT NOT NULL, claimed INTEGER NOT NULL, PRIMARY KEY(code_hash,google_sub));
CREATE TRIGGER IF NOT EXISTS grant_coupon_subscription AFTER INSERT ON coupon_claims BEGIN
    UPDATE coupons SET used=used+1 WHERE code_hash=NEW.code_hash;
    INSERT INTO entitlements (google_sub,expires) VALUES (NEW.google_sub, NEW.claimed)
      ON CONFLICT(google_sub) DO NOTHING;
    UPDATE entitlements SET expires = (
      SELECT unixepoch(datetime(target, printf('+%d days', min(day, CAST(strftime('%d',date(target,'+1 month','-1 day')) AS INTEGER))-1), printf('+%d seconds', base % 86400)))
      FROM (SELECT base, CAST(strftime('%d',base,'unixepoch') AS INTEGER) AS day,
        date(base,'unixepoch','start of month',printf('+%d months', CASE NEW.sku WHEN 'vodub_pass_1m' THEN 1 WHEN 'vodub_pass_3m' THEN 3 WHEN 'vodub_pass_6m' THEN 6 ELSE 12 END)) AS target
        FROM (SELECT max(expires,NEW.claimed) AS base))
    ) WHERE google_sub=NEW.google_sub;
END;
