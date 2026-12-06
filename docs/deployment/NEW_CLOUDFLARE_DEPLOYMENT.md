# New Cloudflare deployment checklist

This is a preparation guide. No Cloudflare resources have been created and no deployment has been performed.

1. Create a Cloudflare Worker in the team's Cloudflare account.
2. Create a new D1 database and bind it as `DB`.
3. Create a new R2 bucket and bind it as `BUCKET`.
4. Configure the Worker entry point as `Backend/worker/index.js` (or use the repository's Wrangler config after completing the placeholders).
5. Apply `Backend/drizzle/0000_shield.sql` to a brand-new database, then `0001_generator.sql`, in order. Do not run the initial schema migration against an existing production database.
6. Provision `OTP_KEY`, `STORAGE_KEY`, and `APK_UPLOAD_KEY` as Worker secrets. Generate fresh random values; never put them in GitHub Actions logs or source files. Preserve `STORAGE_KEY` for the lifetime of encrypted stored objects.
7. Verify `/health`, then run bounded integration tests against the new staging origin using synthetic accounts.
8. Set Android `SHIELD_API_ORIGIN` to the new Worker origin and rebuild.
9. Configure a dedicated Android release signing key stored outside the repository.
10. Publish a signed APK through a versioned GitHub Release only after team review.

Do not reuse the previous deployment ID, database, R2 bucket, or runtime secrets.
