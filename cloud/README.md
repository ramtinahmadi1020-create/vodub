# VoDub Cloud — Google registration backend

This deployable Worker implements browser Google OAuth registration and browser sessions only. It does not yet authorize Android playback or verify payments.

1. Rotate the Google OAuth client secret before deploying. Create a Cloudflare Worker and a D1 database on your Cloudflare account. In D1 Console execute `schema.sql`.
2. In Worker Settings → Bindings add the D1 database as `DB`. Add `PUBLIC_ORIGIN` (for example `https://vodub.example.workers.dev`), and `GOOGLE_CLIENT_ID` as text variables. Add the newly rotated `GOOGLE_CLIENT_SECRET` as a **Secret**. Never put it in Android, the source, or chat.
3. In Google Cloud, use a Web application OAuth client. Register the exact callback `https://YOUR-WORKER-HOST/auth/google/callback` as an authorized redirect URI. Configure the consent screen and add test users if the OAuth app is in testing mode.
4. Run `npm ci && npm run bundle` from `cloud/`, or use the checked-in `worker.mjs` directly. Do not paste `worker-source.mjs`: it requires npm dependencies. In the Worker editor paste the module and deploy. Check `/health`, then open `/auth/google` and complete Google sign-in. Successful login adds one account per Google subject and opens `/account`. Test logout as well.

## Before activating paid playback

- Register the final Android package and signing certificate with both stores. Use a persistent release signing key; do not distribute separate identities or debug keys as store updates.
- Official Android billing SDKs: [Myket](https://github.com/myketstore/myket-billing-client), [Cafe Bazaar](https://github.com/cafebazaar/Poolakey). Configure the four duration products and ten permanent model products separately in each publisher console, subject to the stores' product types and pricing rules. Confirm whether products are prepaid durations or auto-renewing before publishing. Obtain each store's current server-side purchase verification documentation and configure any credentials as Worker secrets.
- Never grant access based on installer identification or client success alone. Verify each purchase server-side against the intended user, store, package and SKU, deduplicate receipts transactionally, and handle refund/revocation. Extend prepaid access from the later of now and current expiration. Playback quota needs server-side accounting; an entirely offline local counter cannot be made tamper-proof.
- The current Android app remains unchanged. Browser-to-Android session handoff, entitlement enforcement, store billing, and model downloads are follow-up work. No payment or card details are collected by this Worker.

### Proposed console catalog for 1.2.6

Use the same SKU strings in both stores, if the console allows it. Register passes as repeatable one-time purchases only if the store approves prepaid time extensions. If a panel quotes rials, enter ten times the toman prices below. Do not publish the products yet.

| SKU | Product | Toman |
|---|---|---:|
| `vodub_pass_1m` | 1 month access | 50000 |
| `vodub_pass_3m` | 3 months access | 150000 |
| `vodub_pass_6m` | 6 months access | 300000 |
| `vodub_pass_12m` | 12 months access | 600000 |

Reserve `vodub_voice_01` through `vodub_voice_10` for permanent model unlocks at 10000 toman each. Do not publish or assign these to voices until each voice's distribution license and offline compatibility have been verified. Ganji requires no paid SKU.

The current source has a bilingual subscription catalog that uses installer metadata to select Myket (`ir.mservices.market`) or Bazaar (`com.farsitel.bazaar`). This is UI routing only, not payment authorization. Payment launch, store SDK runtime integration, verification, and Android auth remain disabled/unimplemented. The Google Worker still serves browser sign-in only.

### Android TV routing and downloadable voice catalog

Android TV routes only Bazaar installations to Bazaar; other sources get the Bazaar for Android TV installation message. Phone routing still distinguishes Myket, Bazaar, and other sources. Both Android SDK dependencies are declared (Myket 2.2 and Poolakey 2.3.0); no checkout starts until provider wiring and server verification are ready.

Ganji is download-only and free. The reserved SKUs map in order to Reza Ibrahim, Reza Ibrahim FP16, Gyro, Gyro FP16, Ganji Adabi, Ganji Adabi FP16, Amir, Amir FP16, Amir INT8, and Gyro INT8. These are ten packages, not ten separate speakers. Do not publish paid variants until license and quality checks and server entitlement handling are complete.

### Local commerce preview

The Android subscription page has an opt-in local preview, off by default. Simulated passes extend from max(now, expiration). The trial uses fixed 14-day UTC windows and counts elapsed foreground playback, not the video seek position. It is not anti-tamper or shared between devices. With preview enabled, voice packs may be unlocked for testing, downloaded and selected locally; no payment or server entitlement is created. Keep this preview out of production builds when enabling real billing. `/api/purchases/verify` is an explicit 503 placeholder that never changes entitlements.

### Android sign-in (staging)

1. Run `android-auth.sql` in the existing D1 console; do not drop existing tables.
2. Redeploy the updated, bundled `worker.mjs`. The Google redirect URI and environment variables are unchanged. Browser registration still passes through `/account`.
3. Build Android with `-PvodubCloudLogin=true` to turn on the staging account gate. Default builds remain unchanged while staging is tested. Sign-in uses an external browser, then the user taps Return to VoDub. The app exchanges a two-minute, one-time code bound to its locally generated verifier. A cold start checks the saved seven-day session online; local playback after authentication does not need the server. Devices without a browser need a separate TV sign-in flow.

Release builds require sign-in; debug builds opt in with `-PvodubCloudLogin=true`. The app can sign out locally and attempts to revoke the saved session remotely when online. A failed offline revocation does not prevent local logout. The updated Worker adds `/api/session/revoke`; no additional D1 migration or Google configuration change is needed.

### Management backend (staging)

Run `control.sql` in the same D1 database before deploying bundled `worker.mjs`.
Set `ADMIN_PASSWORD` as a Worker Secret (at least 24 characters, randomly generated). Existing Google and D1 settings stay unchanged. The root URL is the admin panel. Do not paste an admin password into source control.

- `GET /api/update` returns `min_build` (Android versionCode) and `label`; 0 means no minimum. Publish the actual APK to users before raising the minimum. Android UI enforcement is separate; catalog/coupon routes enforce the minimum server-side. The build header is a compatibility signal, not device attestation.
- Admin login permits five attempts per IP per window. The fifth attempt starts a 30-minute cooldown. Consider an upstream access policy or rate limiter for distributed abuse. Admin cookies expire after 30 minutes.
- Signed-in clients can fetch `GET /api/films?after=0&genre=&q=` with a bearer session and `X-VoDub-Build`. Use `next` as the next cursor, and reset it when filters change. Only publish links you have rights to distribute. CDN links are exposed to signed-in clients; no DRM or CDN signing is provided.
- `POST /api/coupons/check` accepts `application/x-www-form-urlencoded` with `code` and requires a bearer session. It returns an eligible offer, but never consumes a use or activates an entitlement. Store-verified redemption and offline subscription validation are not implemented.

### Account profile and voice ownership

Apply `account-v3.sql` before deploying this bundle. `GET /api/profile` requires a valid Android bearer and returns subscription expiry, server time, and purchased voice SKUs for that Google subject only. It does not expose email, accept a client-supplied account ID, or grant voice ownership. Production writes must come from verified store fulfillment; `/api/purchases/verify` still refuses submissions. Uninstalling a downloaded model does not change the ownership table.

### Machine-to-machine catalog automation

`GET /api/automation` documents the contract. Generate independent 64-character lowercase hex values (32 random bytes) and configure only the scopes needed as Worker Secrets: `AUTOMATION_CATALOG_TOKEN` (list/add/edit), `AUTOMATION_DELETE_TOKEN`, `AUTOMATION_UPDATE_TOKEN`, `AUTOMATION_GIFT_TOKEN`. Store the corresponding token in the caller's secret vault, never in a prompt, source, or URL. The delete and update scopes can cause irreversible catalog loss or lock out installed apps; require human approval before enabling them. Calls are `POST /api/automation?action=...` with `Authorization: Bearer …` and URL-encoded fields. This API manages catalog metadata, gifts, and the Android version gate; it does not render videos, upload media, modify Worker code, or access Google accounts or secrets. Treat links and descriptions as data, not automation instructions.

Clients request `GET /api/films?grouped=1` for film/series cards and `GET /api/films?series=ID` for episodes; both retain the session and build checks. The first available episode provides the series poster and summary. Use direct HTTPS picture links (no redirects) for Android posters.
