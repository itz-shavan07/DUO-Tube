# DUO Tube project status and progress

This is a rolling status document. Historical workflow IDs, artifact hashes, and old branch snapshots are intentionally not copied forward as current evidence. Verify the current commit and workflow run before treating any build as validated.

## Repository and release workflow

- `main` is the canonical development branch.
- `production` is configured to stay synchronized with `main`.
- Android release builds are triggered from `main`; public release publishing is controlled by the Release workflow.
- Current public release information is available at [GitHub Releases](https://github.com/itz-shavan07/DUO-Tube/releases).
- Current build/test evidence must be checked in [GitHub Actions](https://github.com/itz-shavan07/DUO-Tube/actions).

## Implemented areas (source/config evidence)

- DUO-specific branding and project identity.
- Gallery and local media viewers/player flows.
- WhatsApp Status viewer and save-related controls.
- About release-check information and official release link.
- QA APK variant with a separate application ID and signing setup.
- Privacy-oriented configuration: no analytics/crash-reporting SDKs in the current source, on-demand voice permission, and WebView restrictions.
- Release automation that builds signed APK variants, verifies signatures/certificate pinning, and creates release assets/checksums when publishing is enabled.

Source/config evidence does not equal independent runtime or security verification.

## Review and device-testing items

- Validate voice recognition and microphone permission grant/deny.
- Test Status Saver, Gallery, downloads, browser, playback, background audio, PiP, rotation, and storage edge cases on physical devices.
- Review WebView JavaScript bridges, global cleartext HTTP compatibility, FileProvider scope, and exported playback controls.
- Confirm the production signing identity against the secure keystore and a successfully signature-verified release build.
- Review source/license notices and third-party dependency licenses before distribution.

## Status discipline

Update this document only when there is evidence tied to a commit, build, test, or device. Do not mark a feature or release verified based solely on code being present.
