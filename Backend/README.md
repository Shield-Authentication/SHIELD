# SHIELD backend

The backend is a JavaScript Cloudflare Worker with D1 for relational data and R2 for encrypted PDF objects. The Android client API origin is configured through the Gradle property `SHIELD_API_ORIGIN`.

## Runtime and local checks

Use Node.js 24. There are no npm runtime dependencies.

```bash
node --test tests/backend.test.js
node scripts/build.mjs
```

The build script generates `dist/server/index.js`. `dist/` is generated output and is not committed. The tests use local test doubles; they do not certify a live Cloudflare deployment. `SHIELD_LIVE` can be set to a staging HTTPS origin for bounded live checks, but those tests create disposable `example.com` accounts and consume real rate limits. Use only a dedicated staging environment.

## Implementation

- `worker/index.js`: accounts, password verification, risk decisions, ordered verification, device challenges, sessions and restricted permissions.
- `worker/connected.js`: vault, document storage, device actions and credential removal.
- `worker/generator.js`: separate PIN-protected code generator.
- `drizzle/`: ordered SQL migrations.

The risk policy is deterministic course policy, not a trained/calibrated fraud model. Some context signals are client-asserted. The hosting network supplies approximate country/IP context.

## New Cloudflare deployment

See [`../docs/deployment/NEW_CLOUDFLARE_DEPLOYMENT.md`](../docs/deployment/NEW_CLOUDFLARE_DEPLOYMENT.md). The repository includes `wrangler.toml.example`; copy it to `wrangler.toml`, create new resources in the team's Cloudflare account, and replace all placeholders before deployment. Do not reuse the previous deployment's Worker, database, bucket, or secrets.

Bindings required by the Worker:

- `DB`: Cloudflare D1 database.
- `BUCKET`: Cloudflare R2 bucket.

Provision these Worker secrets directly using Wrangler or the Cloudflare dashboard; never commit their values:

- `OTP_KEY`: random 32-byte standard Base64 HMAC key for flow-bound codes.
- `STORAGE_KEY`: random 32-byte Base64 AES key. Preserve it while encrypted objects exist; replacing it makes existing content unreadable.
- `APK_UPLOAD_KEY`: high-entropy operator-only credential for APK upload endpoint.

For a brand-new database, apply `0000_shield.sql` followed by `0001_generator.sql`. Never apply the initial schema migration to an existing database without a reviewed migration plan and backup.

## API and security limitations

Passwords currently use PBKDF2-SHA256 with 100,000 iterations due to the documented WebCrypto host constraint; reassess before production. Stored bodies/PDFs use server-held AES-GCM, not end-to-end encryption; titles and metadata are readable to the operator. The authenticator PIN is an additional same-app knowledge check, not an independent external possession factor. No independent commercial audit, penetration certification, or load certification has been completed. Use fictional study data only.
