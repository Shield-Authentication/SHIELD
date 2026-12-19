# Baseline test evidence

## Historical baseline
The supplied `SHIELD_Test_Status.txt` records historical verification for the submitted baseline (21 compiled backend checks, 19 Android JVM tests, and selected Android emulator walkthroughs).

## Fresh verification (December 2026)
- **Backend source tests (`Backend/tests/backend.test.js`):** 21/21 passed (Node.js 26.8.2).
- **Backend compiled bundle (`SHIELD_COMPILED=1`):** 21/21 passed against `Backend/dist/server/index.js`.
- **Live Cloudflare Worker (`https://shield-api.shield-auth-api.workers.dev`):**
  - `GET /health` returned `HTTP/2 200` with `{"service":"SHIELD","version":"2.2-generator","database":true}`.
  - `SHIELD_LIVE` suite: 19/19 executed flows passed (auth, device key signature & replay rejection, OTP code delivery, duress/`RESTRICTED` isolation, `HIGH`-risk escalation, recovery key rotation, session reassessment, cross-account isolation, 1.5 MB encrypted PDF round-trip and deletion on R2, PIN-protected code generator and 5-attempt lockout). Tests 20 and 21 returned `HTTP 429` due to the live `20 registrations / 10 min / IP` rate limit.
- **Android unit tests (`:app:testDebugUnitTest`):** 19/19 passed (`RiskPolicyTest`: 9, `SafetyBackupTest`: 7, `SignatureEncodingTest`: 3).
- **Android builds:** Debug and signed release APKs built cleanly with `-PSHIELD_API_ORIGIN=https://shield-api.shield-auth-api.workers.dev` on JDK 17 / Android SDK 35.

Physical Android handset/OEM biometric behavior and independent security certification remain unverified. Use synthetic test data only.
