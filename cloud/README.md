# VoDub Cloud — Google registration backend

This deployable Worker implements browser Google OAuth registration and browser sessions only. It does not yet authorize Android playback or verify payments.

1. Rotate the Google OAuth client secret before deploying. Create a Cloudflare Worker and a D1 database on your Cloudflare account. In D1 Console execute `schema.sql`.
2. In Worker Settings → Bindings add the D1 database as `DB`. Add `PUBLIC_ORIGIN` (for example `https://vodub.example.workers.dev`), and `GOOGLE_CLIENT_ID` as text variables. Add the newly rotated `GOOGLE_CLIENT_SECRET` as a **Secret**. Never put it in Android, the source, or chat.
3. In Google Cloud, use a Web application OAuth client. Register the exact callback `https://YOUR-WORKER-HOST/auth/google/callback` as an authorized redirect URI. Configure the consent screen and add test users if the OAuth app is in testing mode.
4. Run `npm ci && npm run bundle` from `cloud/`, or use the supplied single bundled module. In the Worker editor paste the module and deploy. Check `/health`, then open `/auth/google` and complete Google sign-in. Successful login adds one account per Google subject and opens `/account`. Test logout as well.

## Before activating paid playback

- Register the final Android package and signing certificate with both stores. Use a persistent release signing key; do not distribute separate identities or debug keys as store updates.
- Official Android billing SDKs: [Myket](https://github.com/myketstore/myket-billing-client), [Cafe Bazaar](https://github.com/cafebazaar/Poolakey). Configure the four duration products and ten permanent model products separately in each publisher console, subject to the stores' product types and pricing rules. Confirm whether products are prepaid durations or auto-renewing before publishing. Obtain each store's current server-side purchase verification documentation and configure any credentials as Worker secrets.
- Never grant access based on installer identification or client success alone. Verify each purchase server-side against the intended user, store, package and SKU, deduplicate receipts transactionally, and handle refund/revocation. Extend prepaid access from the later of now and current expiration. Playback quota needs server-side accounting; an entirely offline local counter cannot be made tamper-proof.
- The current Android app remains unchanged. Browser-to-Android session handoff, entitlement enforcement, store billing, and model downloads are follow-up work. No payment or card details are collected by this Worker.
