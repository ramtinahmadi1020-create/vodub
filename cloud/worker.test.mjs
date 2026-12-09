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
