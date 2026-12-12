import { jwtVerify, createRemoteJWKSet } from 'jose';
import { control } from "./control.mjs";

const keys = createRemoteJWKSet(new URL('https://www.googleapis.com/oauth2/v3/certs'));
const random = () => Array.from(crypto.getRandomValues(new Uint8Array(32)), b => b.toString(16).padStart(2, '0')).join('');
const hash = async value => Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(value))), b => b.toString(16).padStart(2, '0')).join('');
const cookie = (name, value, age) => `__Host-${name}=${value}; Path=/; Secure; HttpOnly; SameSite=Lax; Max-Age=${age}`;
const getCookie = (request, name) => (request.headers.get('Cookie') || '').split(';').map(x => x.trim()).find(x => x.startsWith(`__Host-${name}=`))?.split('=')[1];
const response = (body, status = 200, headers = {}) => new Response(body, { status, headers: {
  'Cache-Control': 'no-store', 'Referrer-Policy': 'no-referrer', 'X-Content-Type-Options': 'nosniff',
  'Content-Security-Policy': "default-src 'none'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'",
  ...headers,
} });
const validToken = value => typeof value === 'string' && /^[a-f0-9]{64}$/.test(value);

export default {
  async fetch(request, env) {
    try {
      const url = new URL(request.url);
      if (request.method === 'GET' && url.pathname === '/health') return response('ok');
      const origin = new URL(env.PUBLIC_ORIGIN).origin;
      if (url.origin !== origin) return response('Wrong origin', 400);
      const managed = await control(request, env, url, {hash, random, cookie, getCookie, response});
      if (managed) return managed;
      // Reserved contract only: provider verification and entitlement writes are not configured.
      if (request.method === 'POST' && url.pathname === '/api/purchases/verify') {
        return response(JSON.stringify({ error: 'purchase_verification_not_configured' }), 503,
          { 'Content-Type': 'application/json; charset=utf-8' });
      }
      if (request.method === 'POST' && url.pathname === '/api/session/revoke') {
        const match = /^Bearer ([a-f0-9]{64})$/.exec(request.headers.get('Authorization') || '');
        if (!match) return response('Unauthorized', 401);
        await env.DB.prepare('DELETE FROM sessions WHERE session_hash = ?').bind(await hash(match[1])).run();
        return response(null, 204);
      }
      if (request.method === 'GET' && url.pathname === '/api/session') {
        const match = /^Bearer ([a-f0-9]{64})$/.exec(request.headers.get('Authorization') || '');
        if (!match) return response('Unauthorized', 401);
        const active = await env.DB.prepare('SELECT 1 FROM sessions WHERE session_hash = ? AND expires > ?')
          .bind(await hash(match[1]), Math.floor(Date.now() / 1000)).first();
        return response(active ? 'ok' : 'Unauthorized', active ? 200 : 401);
      }
      if (request.method === 'POST' && url.pathname === '/api/auth/android/exchange') {
        const reader = request.body?.getReader();
        if (!reader) return response('Invalid request', 400);
        let body = '', bytes = 0;
        while (true) {
          const {done, value} = await reader.read();
          if (done) break;
          if ((bytes += value.length) > 512) { await reader.cancel(); return response('Request too large', 413); }
          body += new TextDecoder().decode(value);
        }
        let input;
        try { input = JSON.parse(body); } catch { return response('Invalid request', 400); }
        if (!validToken(input?.verifier) || (input.code !== null && !validToken(input.code))) return response('Invalid request', 400);
        const now = Math.floor(Date.now() / 1000);
        const challenge = await hash(input.verifier);
        const row = input.code === null
          ? await env.DB.prepare('DELETE FROM android_codes WHERE code_hash = (SELECT code_hash FROM android_codes WHERE challenge = ? AND expires > ? ORDER BY expires DESC LIMIT 1) RETURNING google_sub').bind(challenge, now).first()
          : await env.DB.prepare('DELETE FROM android_codes WHERE code_hash = ? AND challenge = ? AND expires > ? RETURNING google_sub').bind(await hash(input.code), challenge, now).first();
        if (!row) return response(input.code === null ? null : 'Invalid or expired code', input.code === null ? 204 : 401);
        const session = random();
        await env.DB.prepare('INSERT INTO sessions VALUES (?, ?, ?)').bind(await hash(session), row.google_sub, now + 604800).run();
        return response(JSON.stringify({session}), 200, {'Content-Type': 'application/json'});
      }
      const callback = `${origin}/auth/google/callback`;
      if (request.method === 'GET' && url.pathname === '/auth/google') {
        const android = url.searchParams.get('android_challenge');
        if (android !== null && !validToken(android)) return response('Invalid challenge', 400);
        const state = random(), nonce = random(), verifier = random();
        const challenge = btoa(String.fromCharCode(...new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(verifier)))))
          .replaceAll('+', '-').replaceAll('/', '_').replace(/=+$/, '');
        const now = Math.floor(Date.now() / 1000);
        await env.DB.batch([
          env.DB.prepare('DELETE FROM oauth_attempts WHERE expires <= ?').bind(now),
          env.DB.prepare('INSERT INTO oauth_attempts VALUES (?, ?, ?, ?)').bind(await hash(state), nonce, verifier, now + 600),
        ]);
        if (android) await env.DB.batch([
          env.DB.prepare('DELETE FROM android_oauth WHERE expires <= ?').bind(now),
          env.DB.prepare('INSERT INTO android_oauth VALUES (?, ?, ?)').bind(await hash(state), android, now + 600),
        ]);
        const google = new URL('https://accounts.google.com/o/oauth2/v2/auth');
        google.search = new URLSearchParams({client_id: env.GOOGLE_CLIENT_ID, redirect_uri: callback,
          response_type: 'code', scope: 'openid', state, nonce, code_challenge: challenge, code_challenge_method: 'S256'}).toString();
        return response(null, 302, { Location: google.href, 'Set-Cookie': cookie('oauth', state, 600) });
      }
      if (request.method === 'GET' && url.pathname === '/auth/google/callback') {
        const state = url.searchParams.get('state'), code = url.searchParams.get('code');
        if (!validToken(state) || state !== getCookie(request, 'oauth') || !code || code.length > 4096) return response('Sign-in canceled or invalid. Start again.', 400);
        const now = Math.floor(Date.now() / 1000);
        const attempt = await env.DB.prepare('DELETE FROM oauth_attempts WHERE state_hash = ? AND expires > ? RETURNING nonce, verifier').bind(await hash(state), now).first();
        if (!attempt) return response('Sign-in expired. Start again.', 400);
        const exchange = await fetch('https://oauth2.googleapis.com/token', { method: 'POST',
          body: new URLSearchParams({ code, code_verifier: attempt.verifier, client_id: env.GOOGLE_CLIENT_ID,
            client_secret: env.GOOGLE_CLIENT_SECRET, grant_type: 'authorization_code', redirect_uri: callback }) });
        if (!exchange.ok) return response('Google sign-in failed. Start again.', 502);
        const { id_token: token } = await exchange.json();
        let claims;
        try {
          ({ payload: claims } = await jwtVerify(token, keys, { issuer: ['https://accounts.google.com', 'accounts.google.com'],
            audience: env.GOOGLE_CLIENT_ID, algorithms: ['RS256'], requiredClaims: ['exp', 'iat', 'sub', 'nonce'], maxTokenAge: '10 minutes' }));
        } catch { return response('Google identity could not be verified.', 401); }
        if (claims.nonce !== attempt.nonce || typeof claims.sub !== 'string' || !claims.sub || claims.sub.length > 255 || (claims.azp && claims.azp !== env.GOOGLE_CLIENT_ID)) return response('Invalid identity', 401);
        const session = random();
        await env.DB.batch([
          env.DB.prepare('INSERT INTO accounts (google_sub, created) VALUES (?, ?) ON CONFLICT DO NOTHING').bind(claims.sub, now),
          env.DB.prepare('DELETE FROM sessions WHERE expires <= ?').bind(now),
          env.DB.prepare('INSERT INTO sessions VALUES (?, ?, ?)').bind(await hash(session), claims.sub, now + 86400 * 7),
        ]);
        const app = await env.DB.prepare('DELETE FROM android_oauth WHERE state_hash = ? AND expires > ? RETURNING challenge')
          .bind(await hash(state), now).first();
        if (app) {
          const code = random();
          await env.DB.batch([
            env.DB.prepare('DELETE FROM android_codes WHERE expires <= ? OR challenge = ?').bind(now, app.challenge),
            env.DB.prepare('INSERT INTO android_codes VALUES (?, ?, ?, ?)').bind(await hash(code), app.challenge, claims.sub, now + 120),
          ]);
          const handoff = `vodub-auth://login/return?code=${code}`;
          return response(`<meta charset=utf-8><meta name=viewport content="width=device-width"><meta http-equiv=refresh content="0;url=${handoff}"><title>Sign-in complete</title><p>Sign-in complete. If the app does not open, use the link or return to it manually.</p><a href="${handoff}">Return to app</a>`, 200,
            {'Content-Type': 'text/html; charset=utf-8', 'Set-Cookie': cookie('oauth', '', 0)});
        }
        const result = response(null, 303, { Location: '/account' });
        result.headers.append('Set-Cookie', cookie('oauth', '', 0));
        result.headers.append('Set-Cookie', cookie('session', session, 86400 * 7));
        return result;
      }
      if (request.method === 'GET' && url.pathname === '/account') {
        const session = getCookie(request, 'session');
        if (!validToken(session)) return response('Not signed in', 401);
        const row = await env.DB.prepare('SELECT 1 AS active FROM sessions WHERE session_hash = ? AND expires > ?').bind(await hash(session), Math.floor(Date.now() / 1000)).first();
        if (!row) return response('Session expired', 401);
        return response('<!doctype html><meta charset=utf-8><title>VoDub</title><h1>Signed in to VoDub</h1><form method=post action=/logout><button>Sign out</button></form>', 200, {'Content-Type': 'text/html; charset=utf-8'});
      }
      if (request.method === 'POST' && url.pathname === '/logout') {
        if (request.headers.get('Origin') !== origin) return response('Wrong origin', 403);
        const session = getCookie(request, 'session');
        if (validToken(session)) await env.DB.prepare('DELETE FROM sessions WHERE session_hash = ?').bind(await hash(session)).run();
        return response('Signed out', 200, {'Set-Cookie': cookie('session', '', 0)});
      }
      return response('Not found', 404);
    } catch { return response('Service temporarily unavailable', 503); }
  },
};
