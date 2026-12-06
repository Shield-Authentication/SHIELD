# GitHub Organization publication checklist

This repository draft has not been published. Complete these steps with the team before creating the public repository.

## 1. Create the organization repository

1. Create or select the GitHub Organization controlled by the project team.
2. Create a new repository named `SHIELD`.
3. Set visibility to **Private** initially while the team reviews attribution, permissions, secrets, and the publication draft.
4. Do not initialize the remote repository with a README, license, or `.gitignore` because those files are already present in this prepared copy.
5. Add the team members through Organization → People / Teams.
6. Grant repository write access through a project team; keep organization ownership limited to trusted maintainers.

## 2. Branch model

- `main`: stable releases only.
- `develop`: integration branch for accepted work.
- `feature/<name>` and `fix/<name>`: short-lived work branches.
- Pull requests are required for merges into `develop` and `main`.

After the first push, create `develop` from `main`. Require pull-request review and passing CI before merging to `main`. Consider requiring one approval for `develop` and two approvals for `main` if the team size permits.

## 3. Repository settings

- Disable force pushes and branch deletion on `main`.
- Require pull requests and status checks for `main`.
- Enable Dependabot alerts and secret scanning if available for the organization plan.
- Keep Actions permissions read-only by default.
- Do not add deployment secrets until a new Cloudflare staging environment exists.
- Publish the repository publicly only after every contributor confirms attribution and the team confirms rights to publish all included source and assets.

## 4. First publication sequence

1. Review `CONTRIBUTORS.md` with every team member.
2. Review reused UI and third-party assets for permission/license.
3. Agree on an open-source license; do not add one unilaterally.
4. Push this draft to the private organization repository.
5. Confirm CI passes on GitHub.
6. Review screenshots and docs for personal data and stale service details.
7. Complete a new Cloudflare staging deployment and build a newly signed APK.
8. Make the repository public and create the first tagged release after team approval.
