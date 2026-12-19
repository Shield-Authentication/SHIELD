# SHIELD — Adaptable and Explainable Authentication System

**Team project | Android client + authentication API + encrypted document storage**

SHIELD is a team-built Android authentication and document-management application developed for the CSE547 Usable Security and Privacy project. The implementation combines device-based verification, risk-adaptive authentication flows, scoped sessions, and protected document backup.

> **Publication status:** The repository remains **private** pending team attribution (`CONTRIBUTORS.md`) and license (`LICENSE`) approval. A fresh Cloudflare backend (`https://shield-api.shield-auth-api.workers.dev`) is deployed and verified (see [docs/testing/BASELINE_EVIDENCE.md](docs/testing/BASELINE_EVIDENCE.md)), and a newly signed release APK (`v2.2.1-backup`) is built with a dedicated external keystore.

## Project components

- **Android:** Kotlin, Jetpack Compose, Android Keystore, biometric/device-credential APIs.
- **Backend:** JavaScript Cloudflare Worker, Cloudflare D1, Cloudflare R2.
- **Database:** SQL migrations managed in `Backend/drizzle/`.
- **Testing:** Android JVM unit tests and Node.js backend tests.

## Highlights

- Risk-adaptive sign-in with LOW, MEDIUM, and HIGH policy bands.
- Device-key challenge and signature verification.
- FULL and RESTRICTED session scopes enforced by the backend.
- PIN-protected, flow-bound authenticator code generation.
- Private notes and PDF storage with server-side encryption.
- Encrypted, password-protected safety backup and additive restore.

The risk policy is deterministic and is not a trained fraud-detection model. The in-app PIN is an additional knowledge check, not an independent SMS or external possession factor. See [Security notes](SECURITY.md) and [Backend documentation](Backend/README.md).

## Repository layout

```text
Android/       Android application and JVM tests
Backend/       Worker source, SQL migrations and backend tests
docs/          Architecture, setup, testing and project documentation
.github/       CI workflows and contribution templates
releases/      Release-artifact instructions; binaries are published via GitHub Releases
```

## Build and test

### Backend (Node.js 24)

```bash
cd Backend
node --test tests/backend.test.js
node scripts/build.mjs
```

The build script creates `Backend/dist/`; this generated output is intentionally ignored by Git. For deployment, use the new-owner instructions in [Backend/README.md](Backend/README.md).

### Android (JDK 17, Android SDK 35)

Set the API origin when building. Do not point a public build at the previous team's service.

```bash
cd Android
./gradlew -PSHIELD_API_ORIGIN=https://YOUR-WORKER.workers.dev \
  :app:testDebugUnitTest :app:assembleDebug
```

The default API origin is `https://example.invalid` so an unconfigured build does not silently contact the previous deployment. A dedicated release signing configuration is required before distributing an APK.

## Team and contributions

SHIELD is a collaborative project. See [CONTRIBUTORS.md](CONTRIBUTORS.md) for the contribution record. Team members should use feature branches and pull requests; see [CONTRIBUTING.md](CONTRIBUTING.md). Names and role descriptions must be confirmed by the team before the first public release.

## Documentation

- [Source setup notes](SHIELD_Source_Setup.txt)
- [User guide (text)](SHIELD_User_Guide.txt)
- [Manual test checklist](SHIELD_Manual_Test_Checklist.txt)
- [Historical verification record](SHIELD_Test_Status.txt) — historical evidence, not a fresh end-to-end certification.

## Security and limitations

SHIELD is an educational/team portfolio project and has not undergone an independent commercial security audit, penetration test, or load certification. Review [SECURITY.md](SECURITY.md) before using it. Use fictional test data only.

## License

No open-source license is applied yet. The team must confirm ownership and permissions for all contributed code, UI assets, and dependencies before choosing a license. Until then, all rights are reserved by the respective rights holders.
