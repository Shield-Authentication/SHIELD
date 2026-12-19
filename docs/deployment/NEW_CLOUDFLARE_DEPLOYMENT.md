# New Cloudflare deployment checklist

> **Status (December 2026):** The fresh Cloudflare backend is deployed at `https://shield-api.shield-auth-api.workers.dev` (Worker: `shield-api`, D1 binding: `DB`, R2 binding: `BUCKET`). Both Drizzle migrations (`0000_shield.sql`, `0001_generator.sql`) and all three Worker secrets (`OTP_KEY`, `STORAGE_KEY`, `APK_UPLOAD_KEY`) are configured. Local `Backend/wrangler.toml` is gitignored so account resource IDs are not committed.

1. Create a Cloudflare Worker in the team's Cloudflare account. *(Done)*
2. Create a new D1 database and bind it as `DB`. *(Done)*
3. Create a new R2 bucket and bind it as `BUCKET`. *(Done)*
4. Configure the Worker entry point as `Backend/worker/index.js` (or use a local `Backend/wrangler.toml` copied from `wrangler.toml.example`). *(Done)*
5. Apply `Backend/drizzle/0000_shield.sql` to a brand-new database, then `0001_generator.sql`, in order. Do not run the initial schema migration against an existing production database. *(Done)*
6. Provision `OTP_KEY`, `STORAGE_KEY`, and `APK_UPLOAD_KEY` as Worker secrets. Generate fresh random values; never put them in GitHub Actions logs or source files. Preserve `STORAGE_KEY` for the lifetime of encrypted stored objects. *(Done)*
7. Verify `/health`, then run bounded integration tests against the new staging origin using synthetic accounts. *(Done — `/health` returned HTTP 200 with `database: true`; 19/19 executed `SHIELD_LIVE` checks passed, and tests 20–21 hit the expected `20 / 10 min / IP` registration rate limit.)*
8. Set Android `SHIELD_API_ORIGIN` to the new Worker origin and rebuild. *(Done via `-PSHIELD_API_ORIGIN=https://shield-api.shield-auth-api.workers.dev`; `https://example.invalid` remains the safe default in source control.)*
9. Configure a dedicated Android release signing key stored outside the repository via gitignored `Android/keystore.properties`. *(Done; see `Android/keystore.properties.example`.)*
10. Publish a signed APK through a versioned GitHub Release (and optionally upload it to `/api/admin/apk` with `APK_UPLOAD_KEY`). Keep the repository private until team attribution and licensing are approved.

Do not reuse the previous deployment ID, database, R2 bucket, or runtime secrets.
