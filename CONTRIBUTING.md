# Contributing to SHIELD

## Team workflow

1. Create a feature branch from `develop` using `feature/<short-name>` or `fix/<short-name>`.
2. Keep changes focused and commit with descriptive messages.
3. Run the relevant Android and/or backend tests.
4. Open a pull request into `develop`, describe the change, testing, risks, and screenshots where relevant.
5. Request review from at least one other team member.
6. Merge to `main` only through a release pull request after CI passes.

## Rules

- Never commit credentials, `.env` files, signing keys, real user data, backup archives, or local databases.
- Do not deploy to a shared environment without team approval.
- Do not change database migrations destructively; document migration and rollback considerations.
- Preserve attribution and licensing information for reused code and assets.
- Do not claim security guarantees that have not been tested.
