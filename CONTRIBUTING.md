# Contributing to DUO Tube

Thank you for considering a contribution. This guide explains how to report a problem, propose an improvement, prepare a change, and submit it for review.

## Before you begin

- Read the [Code of Conduct](CODE_OF_CONDUCT.md).
- Search existing issues and pull requests to avoid duplicate work.
- For large changes, open an issue first and discuss scope.
- Keep each pull request focused on one concern.
- Respect upstream QuickTube attribution and all license obligations.
- Do not add support intended to bypass DRM, access controls, paywalls, or other restrictions. Do not submit illegal, privacy-invasive, adult, or piracy-related content or links.

## Report or propose

Use the repository's issue forms:

- **Bug report:** include app version, device/Android version, steps, expected behavior, and observed behavior.
- **Feature request:** explain the problem first, then the proposed solution and alternatives.
- **Site-support report:** provide only the domain and technical details for content you are authorized to access/save. Avoid sharing personal URLs or private media.

Security issues must be reported privately; see [SECURITY.md](SECURITY.md).

## Development setup

### Requirements

- Android Studio (current stable recommended)
- JDK 21
- Android SDK configured for this project

### Clone and build

```bash
git clone https://github.com/itz-shavan07/DUO-Tube.git
cd DUO-Tube
./gradlew :app:assembleDebug
```

### Tests

Run the relevant tests before submitting:

```bash
./gradlew testDebugUnitTest
```

For broader CI checks, see [`.github/workflows/ci.yml`](.github/workflows/ci.yml). Do not claim a test passed unless you ran it and confirmed the result.

## Branch and pull-request workflow

1. Fork the repository, if you are an external contributor.
2. Create a descriptive branch from the current `main`, for example `feature/short-description` or `fix/short-description`.
3. Make a focused change and add/update tests when appropriate.
4. Run the relevant build and tests.
5. Push your branch and open a pull request **against `main`**.
6. Fill in the pull-request template, including testing evidence and screenshots for UI changes.
7. Respond to review feedback with follow-up commits.

The maintainer manages official releases. Contributors must not push to `production`, create official release tags, or publish releases unless explicitly authorized.

## Architecture and code quality

Read [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) before substantial code changes.

- Features should not depend on other feature modules.
- Shared functionality belongs in appropriate `core` modules.
- Prefer interfaces and existing dependency-injection patterns over direct implementation coupling.
- Reuse the established design system and existing conventions.
- Keep expensive work off the main thread.
- Add tests for pure logic, parsers, resolvers, and regression fixes where feasible.
- Avoid introducing dependencies without discussing their maintenance, APK-size, security, and license impact.

## Style and commits

- Follow Kotlin's official style and the repository's `.editorconfig`.
- Match surrounding code.
- Explain why in comments; avoid comments that merely restate code.
- Use concise, imperative commit subjects, e.g. `Fix status viewer lifecycle` or `Add player regression test`.
- Reference related issues in the commit or PR body when useful.

## Pull-request checklist

- [ ] The change is focused and clearly described.
- [ ] I reviewed the architecture and relevant project documentation.
- [ ] Relevant build/tests were run and their results are reported.
- [ ] UI changes include screenshots or a recording where practical.
- [ ] No secrets, credentials, keystores, personal data, or private media are included.
- [ ] User-facing text is clear and appropriate.
- [ ] License and third-party requirements are respected.

## Never commit

Do not commit `local.properties`, signing configuration, keystores, private keys, tokens, passwords, `.env` files, private service-account files, or personal data. Check the diff and staged files before pushing.

## License

Contributions are submitted under the repository's existing **GNU GPL v3.0** license, subject to the project's applicable upstream and third-party rights. See [LICENSE](LICENSE). Do not change the project's license or remove upstream notices through a contribution.
