# Release artifacts

Distributable APKs are attached to versioned GitHub Releases rather than committed to Git. The APK from the original archive is intentionally excluded because it targets the previous backend deployment and uses the previous sideload signing identity.

The fresh signed `2.2.1-backup` release APK targets `https://shield-api.shield-auth-api.workers.dev` and uses a dedicated RSA-4096 release signing keystore kept outside source control.
