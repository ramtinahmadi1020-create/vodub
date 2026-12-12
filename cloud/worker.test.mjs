import assert from 'node:assert/strict';
import test from 'node:test';
import worker from './worker.mjs';
const env = { PUBLIC_ORIGIN: 'https://example.test' };
const request = (path, options) => new Request(`https://example.test${path}`, options);
test('health and unauthenticated routes do not need a database', async () => {
  assert.equal((await worker.fetch(request('/health'), env)).status, 200);
  assert.equal((await worker.fetch(request('/account'), env)).status, 401);
  assert.equal((await worker.fetch(request('/auth/google/callback?code=a&state=b'), env)).status, 400);
  assert.equal((await worker.fetch(request('/logout', {method: 'POST'}), env)).status, 403);
});
test('login generates nonce, state, and PKCE challenge with a secure state cookie', async () => {
  const db = { prepare: () => ({ bind: () => ({}) }), batch: async () => {} };
  const result = await worker.fetch(request('/auth/google'), {...env, DB: db, GOOGLE_CLIENT_ID: 'test-client'});
  assert.equal(result.status, 302);
  const url = new URL(result.headers.get('location'));
  assert.equal(url.origin, 'https://accounts.google.com');
  assert.equal(url.searchParams.get('code_challenge_method'), 'S256');
  assert.match(url.searchParams.get('nonce'), /^[a-f0-9]{64}$/);
  assert.match(result.headers.get('set-cookie'), /Secure; HttpOnly; SameSite=Lax/);
});

test('placeholder verifier rejects all purchase submissions', async () => {
  const result = await worker.fetch(request('/api/purchases/verify', {method: 'POST', body: '{}'}), env);
  assert.equal(result.status, 503);
  assert.deepEqual(await result.json(), {error: 'purchase_verification_not_configured'});
});

test('mobile endpoints reject requests without a valid code or bearer', async () => {
  assert.equal((await worker.fetch(request('/api/session'), env)).status, 401);
  assert.equal((await worker.fetch(request('/auth/google?android_challenge=bad'), env)).status, 400);
  assert.equal((await worker.fetch(request('/api/auth/android/exchange', {method: 'POST', body: '{}'}), env)).status, 400);
});

test('mobile logout requires bearer and deletes only the hashed session', async () => {
  const path = '/api/session/revoke';
  assert.equal((await worker.fetch(request(path, {method: 'POST'}), env)).status, 401);
  let bound;
  const DB = { prepare: sql => {
    assert.equal(sql, 'DELETE FROM sessions WHERE session_hash = ?');
    return { bind: value => { bound = value; return { run: async () => {} }; } };
  } };
  const token = 'b'.repeat(64);
  const result = await worker.fetch(request(path, {method: 'POST', headers: {Authorization: `Bearer ${token}`}}), {...env, DB});
  assert.equal(result.status, 204);
  assert.match(bound, /^[a-f0-9]{64}$/);
  assert.notEqual(bound, token);
});

test('Android exchange binds the code to its verifier and rejects replay', async () => {
  const digest = async value => Buffer.from(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(value))).toString('hex');
  const code = 'a'.repeat(64), verifier = 'b'.repeat(64);
  const expected = [await digest(code), await digest(verifier)];
  let consumed = false, stored;
  const DB = { prepare: sql => ({bind: (...args) => ({
    first: async () => {
      assert.match(sql, /DELETE FROM android_codes WHERE code_hash = \? AND challenge = \? AND expires > \? RETURNING google_sub/);
      if (consumed || args[0] !== expected[0] || args[1] !== expected[1]) return null;
      consumed = true;
      return {google_sub: 'test-subject'};
    },
    run: async () => { assert.match(sql, /INSERT INTO sessions/); stored = args; },
  })}) };
  const exchange = proof => worker.fetch(request('/api/auth/android/exchange', {
    method: 'POST', body: JSON.stringify({code, verifier: proof}),
  }), {...env, DB});
  assert.equal((await exchange('c'.repeat(64))).status, 401);
  const result = await exchange(verifier);
  assert.equal(result.status, 200);
  const {session} = await result.json();
  assert.deepEqual(stored.slice(0, 2), [await digest(session), 'test-subject']);
  assert.equal((await exchange(verifier)).status, 401);
});

test('update policy blocks older builds from catalog before session lookup', async () => {
  const policy = {min_build: 13, label: '1.2.6'};
  const DB = {prepare(sql) { assert.match(sql, /FROM release_policy/); return {first: async () => policy}; }};
  const config = {...env, DB};
  assert.deepEqual(await (await worker.fetch(request('/api/update'),config)).json(),{...policy,exact:true});
  const result = await worker.fetch(request('/api/films',{headers:{'X-VoDub-Build':'12'}}),config);
  assert.equal(result.status,426);
  assert.equal((await result.json()).error,'update_required');
});

test('admin is disabled without a password and refuses cross-origin POST', async () => {
  assert.equal((await worker.fetch(request('/'),env)).status,503);
  const config = {...env,ADMIN_PASSWORD:'example-test-password-24-characters'};
  const page = await worker.fetch(request('/'),config);
  assert.equal(page.status,200);
  assert.equal(page.headers.get('Referrer-Policy'), 'same-origin');
  assert.match(await page.text(),/type=password/);
  assert.equal((await worker.fetch(request('/admin/update',{method:'POST',headers:{Origin:'https://example.invalid'}}),config)).status,403);
});

test('catalog management requires admin, escapes titles, and deletes series only after confirmed same-origin POST', async () => {
  const prepared = [], deletes = [];
  const config = {...env, ADMIN_PASSWORD:'example-test-password-24-characters', DB:{
    prepare(sql) { prepared.push(sql); return {bind: (...args) => ({sql,args,
      first: async () => sql.includes('admin_sessions') ? {active:1} : {id:7,name:'<test>'},
      all: async () => ({results:[{id:7,name:'<test>'}]}),
    })}; },
    async batch(stmts) { deletes.push(...stmts); },
  }};
  assert.equal((await worker.fetch(request('/admin/catalog'),config)).status,401);
  assert.equal(prepared.length,0);
  const headers = {Cookie:`__Host-admin=${'a'.repeat(64)}`};
  const listing = await worker.fetch(request('/admin/catalog?view=series&q=test',{headers}),config);
  assert.match(await listing.text(), /&lt;test&gt;/);
  const path = '/admin/catalog/delete?kind=series&id=7';
  assert.equal((await worker.fetch(request(path,{headers}),config)).status,200);
  assert.equal(deletes.length,0);
  const post = origin => request(path,{method:'POST',headers:{...headers,Origin:origin,'Content-Type':'application/x-www-form-urlencoded'},body:'confirm=yes'});
  assert.equal((await worker.fetch(post('https://other.invalid'),config)).status,403);
  assert.equal(deletes.length,0);
  assert.equal((await worker.fetch(post(new URL(request('/').url).origin),config)).status,303);
  assert.deepEqual(deletes.map(s=>[s.sql,s.args]),[['DELETE FROM episodes WHERE series_id=?',[7]],['DELETE FROM series WHERE id=?',[7]]]);
});

test('profile reads the bearer account only and does not expose the Google identifier', async () => {
  const DB = {prepare(sql) { return {first: async () => { assert.match(sql,/FROM release_policy/); return null; }, bind: (...args) => ({
    first: async () => {
      if (sql.includes('release_policy')) return null;
      if (sql.includes('FROM sessions')) return {google_sub:'session-account'};
      assert.deepEqual(args,['session-account']); return {expires:2000000000};
    },
    all: async () => { assert.match(sql,/FROM voice_entitlements/); assert.deepEqual(args,['session-account']); return {results:[{sku:'vodub_voice_01'}]}; },
  })}; }};
  const config = {...env, DB};
  assert.equal((await worker.fetch(request('/api/profile'),config)).status,401);
  const result = await worker.fetch(request('/api/profile?google_sub=other-account',{headers:{Authorization:`Bearer ${'a'.repeat(64)}`}}),config);
  assert.equal(result.status,200);
  const body = await result.json();
  assert.deepEqual(body.voices,['vodub_voice_01']);
  assert.equal(body.expires,2000000000);
  assert.deepEqual(Object.keys(body).sort(),['expires','server_time','voices']);
});

test('browser return fallback cannot claim a session before Google completes', async () => {
  const DB = {prepare(sql) {
    assert.match(sql,/DELETE FROM android_codes WHERE code_hash = \(SELECT code_hash/);
    return {bind: (challenge, now) => {
      assert.match(challenge,/^[a-f0-9]{64}$/);
      assert.ok(now > 0);
      return {first: async () => null};
    }};
  }};
  const result = await worker.fetch(request('/api/auth/android/exchange',{method:'POST',body:JSON.stringify({code:null,verifier:'b'.repeat(64)})}),{...env,DB});
  assert.equal(result.status,204);
  assert.equal(await result.text(),'');
});

test('automation docs are public but catalog token cannot set version or delete', async () => {
  const token='a'.repeat(64), config={...env,AUTOMATION_CATALOG_TOKEN:token,AUTOMATION_UPDATE_TOKEN:'b'.repeat(64)};
  const docs=await worker.fetch(request('/api/automation'),config);
  assert.equal(docs.status,200);
  assert.ok((await docs.json()).actions.add);
  for(const action of ['update','delete','gift']) {
    assert.equal((await worker.fetch(request(`/api/automation?action=${action}`,{method:'POST',headers:{Authorization:`Bearer ${token}`}}),config)).status,401);
  }
  const DB={prepare(sql){assert.equal(sql,'SELECT * FROM films WHERE id>? ORDER BY id LIMIT 26'); return {bind: cursor=>({all:async()=>{assert.equal(cursor,0);return {results:[{id:1,title:'Demo'}]};}})};}};
  const result=await worker.fetch(request('/api/automation?action=list',{method:'POST',headers:{Authorization:`Bearer ${token}`}}),{...config,DB});
  assert.deepEqual(await result.json(),{items:[{id:1,title:'Demo'}],next:null});
});

test('gift redemption resolves account from session and returns cloud expiry without a store receipt', async () => {
  let claim;
  const DB = {prepare(sql) { return {
    first: async () => null,
    bind: (...args) => ({first: async () => {
      if (sql.includes('FROM sessions')) return {google_sub:'gift-account'};
      if (sql.includes('INSERT INTO coupon_claims')) {
        assert.equal(args[0],'gift-account');
        assert.match(args[2],/^[a-f0-9]{64}$/);
        if (claim) return null;
        claim = args;
        return {sku:'vodub_pass_1m'};
      }
      assert.deepEqual(args,['gift-account']);
      return {expires:2000000000};
    }}),
  }; }};
  const redeem = headers => worker.fetch(request('/api/coupons/redeem',{
    method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded',...headers},body:'code=TEST10',
  }),{...env,DB});
  assert.equal((await redeem({})).status,401);
  const auth={Authorization:`Bearer ${'a'.repeat(64)}`};
  const result=await redeem(auth);
  assert.equal(result.status,200);
  const body=await result.json();
  assert.equal(body.sku,'vodub_pass_1m');
  assert.equal(body.expires,2000000000);
  assert.equal((await redeem(auth)).status,404);
});
