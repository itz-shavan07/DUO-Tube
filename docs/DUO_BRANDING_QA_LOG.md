# DUO Tube branding and QA record

This file is a dated record of project-specific branding and quality-check milestones. It is not a substitute for the current CI run, release notes, or a device test report.

## Branding and privacy/security refinements

- DUO identity and vector welcome/splash artwork are retained.
- Website suggestions were limited to the configured supported destinations.
- Status Saver is accessible from the app navigation.
- About/search identity was updated; the Quick Apps/Games promotional flow was removed.
- In-app APK installation/update permission and flow were removed; the About screen links to official releases.
- Analytics/crash-reporting SDKs and the unused games Remote Config fetch were removed.
- Voice-search permission is requested only when voice search is invoked.
- WebView Safe Browsing and HTTPS mixed-content protections are enabled; SSL errors are cancelled.
- Filtering is applied to supported user-directed routes. Filters cannot classify every item hosted by every allowed website.

## QA evidence

Use workflow run pages and the exact commit SHA for authoritative validation. Historical notes may describe earlier baselines and must not be treated as evidence for the current commit.

- CI: [GitHub Actions](../.github/workflows/ci.yml)
- QA APK: [Build QA APK workflow](../.github/workflows/build-qa-apk.yml)
- Release: [Release workflow](../.github/workflows/release.yml)

## Device QA still matters

Automated builds do not replace testing on real devices. Test permissions, voice recognition, Status Saver, browser, media library, downloads, playback/background behavior, PiP, rotation, storage edge cases, and update/install compatibility on supported devices.
