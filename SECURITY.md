# Security policy

SHIELD is an educational/team portfolio project and is not independently security-audited or certified for production use. Use synthetic accounts and fictional documents only.

## Reporting a vulnerability

Do not publish exploit details, credentials, personal data, or live-account information in a public issue. Contact the repository maintainers privately through the GitHub Organization's security contact once configured. Until that contact is published, coordinate with the project maintainers directly.

## Current documented limitations

- Password derivation currently uses PBKDF2-SHA256 with 100,000 iterations due to the documented WebCrypto host constraint; reassess before production use.
- Stored document bodies and PDFs use server-held AES-GCM keys; this is not end-to-end encryption and metadata remains readable to the operator.
- The authenticator PIN is an additional same-app knowledge factor, not an independent external possession factor.
- Risk scoring is deterministic course policy, not a trained or calibrated fraud model; some context signals are client-asserted.
- Physical-device/OEM biometric, camera, and recovery behavior requires additional validation.
- No independent commercial audit, penetration certification, or load certification has been completed.

Never commit secrets. Provision runtime secrets directly in the hosting provider. Rotate exposed credentials immediately.
