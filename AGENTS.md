# DUO Tube — Agent & maintainer guide

These repository instructions apply to coding agents and human maintainers. Read the relevant documentation before changing code or workflows.

## Source of truth and Git workflow

- `main` is the canonical development branch.
- Keep `production` synchronized with `main` using the repository's configured automation; do not independently rewrite either branch.
- Work on a dedicated feature/fix branch when preparing a review. External contributors work in their forks and open PRs against `main`.
- Do not force-push protected branches or move/delete published release tags.
- Commit messages should be short, imperative, and describe the change.
- Never publish a release or change release configuration unless the maintainer explicitly asks.

## Release rules

- Android releases are built and published by the configured GitHub Actions release workflow. Review [docs/RELEASING.md](docs/RELEASING.md) and [docs/PRODUCTION_READINESS.md](docs/PRODUCTION_READINESS.md).
- Main is the source of truth; production is synchronized automatically. Public release publishing is controlled by the workflow's explicit release input.
- Desktop release workflow is separate. Do not create desktop tags or publish desktop builds unless specifically requested.
- Before any release, verify the exact commit, CI result, signed APKs, checksums, release notes, and approval. Do not state a release is verified unless the evidence exists.

## Secrets and sensitive files

Never commit or reveal:

- `local.properties`, `keystore.properties`, `*.jks`, `*.keystore`, `*.p12`, `*.pem`
- `google-services.json` or private service-account JSON
- `.env` files, tokens, passwords, signing credentials, or private keys
- personal data, private media, or sensitive logs

Check `git status`, the diff, and staged files before committing. Signing secrets belong only in approved GitHub Actions secrets and secure local storage.

## Code and architecture

- Read [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) before substantial changes.
- Features must not depend directly on other features; shared code belongs in `core/*`.
- Use repository interfaces, dependency injection, and existing module conventions.
- Reuse the design system rather than creating unrelated one-off components.
- Keep blocking/expensive work off the UI thread.
- Add tests for pure logic and regressions whenever practical.
- Follow Kotlin official style and `.editorconfig`.
- Consider privacy, security, performance, APK size, and license impact when adding dependencies.

## Privacy and security

- Do not introduce analytics, crash-reporting, or tracking without explicit maintainer review and documented privacy implications.
- Never log user URLs, titles, search terms, file names, tokens, or other sensitive content.
- Review WebView, file-provider, permissions, and exported-component changes carefully.
- Do not weaken security checks simply to make a test pass.

## Validation

Run the relevant checks and report exact results. The CI workflow is the authoritative automated check for the commit it ran on. A local result or a run from another SHA is not evidence that the current commit passed.

## Maintainer communication

If a requirement is ambiguous, ask one focused question before making a risky or irreversible change. Summarize the diff, validation, limitations, and any follow-up required.
