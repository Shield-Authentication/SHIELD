# SHIELD architecture overview

```text
Android app (Kotlin / Jetpack Compose)
  | HTTPS API requests + device public-key challenge
  v
Cloudflare Worker (authentication, risk policy, authorization)
  |
  +--> D1: accounts, devices, flows, sessions, events, vault metadata
  |
  +--> R2: encrypted PDF objects
  |
  +--> Worker secrets: OTP_KEY, STORAGE_KEY, APK_UPLOAD_KEY

Android Keystore: device private key and local token encryption
Android backup file: AES-256-GCM protected export, passphrase-derived key
```

The diagram reflects the supplied source's documented design. It does not imply independent validation of the security properties. See `Backend/README.md` and `SECURITY.md` for implementation details and limitations.
