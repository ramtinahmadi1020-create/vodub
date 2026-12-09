from datetime import datetime, timezone
from pathlib import Path
import sqlite3

base = Path(__file__).parent
with sqlite3.connect(':memory:') as db:
    for file in ('schema.sql', 'control.sql', 'catalog-v2.sql', 'catalog-v2.sql'):
        db.executescript((base / file).read_text())
    epoch = lambda date: int(datetime.fromisoformat(date).replace(tzinfo=timezone.utc).timestamp())
    now = epoch('2026-01-31T12:00:00')
    db.executemany('INSERT INTO accounts VALUES (?,?)', [('one', now), ('two', now)])
    for code, sku, uses in [('a', 'vodub_pass_1m', 1), ('b', 'vodub_pass_3m', 2)]:
        db.execute('INSERT INTO coupons VALUES (?,?,?,?,?,?,?)', (code, code, sku, 100, uses, 0, now + 100))
    claim = '''INSERT INTO coupon_claims SELECT code_hash,?,sku,? FROM coupons
      WHERE code_hash=? AND expires>? AND used<max_uses AND percent=100
      ON CONFLICT(code_hash,google_sub) DO NOTHING RETURNING sku'''
    assert db.execute(claim, ('one', now, 'a', now)).fetchone()
    assert db.execute('SELECT expires FROM entitlements').fetchone() == (epoch('2026-02-28T12:00:00'),)
    assert not db.execute(claim, ('two', now, 'a', now)).fetchone()
    assert db.execute(claim, ('one', now, 'b', now)).fetchone()
    assert not db.execute(claim, ('one', now, 'b', now)).fetchone()
    assert not db.execute(claim, ('two', now+100, 'b', now+100)).fetchone()
    assert db.execute('SELECT expires FROM entitlements').fetchone() == (epoch('2026-05-28T12:00:00'),)
    assert db.execute('SELECT used FROM coupons ORDER BY code_hash').fetchall() == [(1,), (1,)]
print('Catalog migration, calendar-month stacking, quota, expiry, and duplicate claim checks passed')
