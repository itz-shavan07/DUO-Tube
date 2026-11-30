<div align="center">

<img src="docs/assets/duo-banner.svg" alt="DUO Tube — discover, play and manage your media" width="100%"/>

# DUO Tube

**A modern Android media utility — redesigned, maintained and released under the DUO identity.**

[![CI](https://github.com/itz-shavan07/DUO-Tube/actions/workflows/ci.yml/badge.svg)](https://github.com/itz-shavan07/DUO-Tube/actions/workflows/ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/itz-shavan07/DUO-Tube?display_name=tag&color=7c3aed&label=latest)](https://github.com/itz-shavan07/DUO-Tube/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/itz-shavan07/DUO-Tube/total?color=0ea5e9)](https://github.com/itz-shavan07/DUO-Tube/releases)
[![License: GPL v3](https://img.shields.io/badge/license-GPL--3.0-22c55e)](LICENSE)
[![Android](https://img.shields.io/badge/platform-Android-16a34a?logo=android&logoColor=white)](https://www.android.com/)

[**Download latest APK**](https://github.com/itz-shavan07/DUO-Tube/releases/latest) · [Source code](https://github.com/itz-shavan07/DUO-Tube) · [Report a bug](https://github.com/itz-shavan07/DUO-Tube/issues/new?template=bug_report.yml)

</div>

---

## ✦ About DUO

DUO Tube is an Android media utility project built on the open-source QuickTube codebase. It has its own project identity, interface refinements, features, quality checks and release workflow. The project is maintained independently while preserving upstream attribution and applicable license notices.

> **DUO is a community project.** It is not affiliated with, endorsed by, or sponsored by YouTube, Google, Meta, or other third-party services.

## ✨ Highlights

- **Explore & search** — browse supported media sources and search content.
- **Browser tools** — open pages and use supported media-related features.
- **Media management** — organize downloaded and local media in the app.
- **Playback** — in-app playback and background playback features.
- **Status Saver** — save supported statuses that you are authorized to keep.
- **Personalization** — theme and appearance options.
- **Privacy-minded design** — no analytics or crash-reporting SDKs are included in the current app build; see [Privacy](PRIVACY.md).

Feature availability depends on the source website, device, permissions, network, and applicable terms.

## 📲 Download

The latest official Android release is published on GitHub Releases.

<div align="center">

[![Get DUO Tube](https://img.shields.io/badge/GET_DUO_TUBE-Latest_Release-7c3aed?style=for-the-badge&logo=android&logoColor=white)](https://github.com/itz-shavan07/DUO-Tube/releases/latest)

</div>

Choose the APK that matches your device architecture when available, or use the universal APK. Read release notes and verify checksums when provided. Install only releases from this repository.

## 🖼️ Screenshots

<div align="center">

| Home | Formats | Browser |
|:---:|:---:|:---:|
| <img src="docs/screenshots/01_home.jpg" width="220" alt="DUO Tube home screen"/> | <img src="docs/screenshots/02_formats.jpg" width="220" alt="Media formats screen"/> | <img src="docs/screenshots/03_browser.jpg" width="220" alt="In-app browser"/> |
| Watch | Music | Themes |
| <img src="docs/screenshots/04_watch.jpg" width="220" alt="Watch screen"/> | <img src="docs/screenshots/05_music.jpg" width="220" alt="Music screen"/> | <img src="docs/screenshots/06_themes.jpg" width="220" alt="Theme options"/> |

</div>

*Screenshots are repository visuals and may not reflect the exact layout of the newest release.*

## 🛠️ Build from source

### Requirements

- Android Studio (current stable recommended)
- JDK 21
- Android SDK configured for the project

### Build a debug APK

```bash
git clone https://github.com/itz-shavan07/DUO-Tube.git
cd DUO-Tube
./gradlew :app:assembleDebug
```

### Run tests

```bash
./gradlew testDebugUnitTest
```

For the wider repository checks, see [CI workflow](.github/workflows/ci.yml).

## 🔐 Privacy & security

Read [PRIVACY.md](PRIVACY.md) for the current app behavior and [SECURITY.md](SECURITY.md) for responsible vulnerability reporting. Do not post private credentials, keystore files, tokens, or sensitive logs in public issues.

## ⚖️ Responsible use

Use DUO Tube only with media you own, have permission to access/save, or whose source permits the action. Respect copyright, creator rights, website terms, privacy, and local law. The project does not provide permission to bypass access controls or save content unlawfully.

## 🧩 Contributing

Issues, bug reports, and thoughtful improvements are welcome. Before starting work, read:

- [Contribution guide](CONTRIBUTING.md)
- [Code of Conduct](CODE_OF_CONDUCT.md)
- [Security policy](SECURITY.md)

Small, focused changes with clear reproduction steps and tests are easiest to review.

## 🧾 Credits & license

DUO Tube is derived from [QuickTube](https://github.com/devgalib/QuickTube). Upstream copyright, attribution, license obligations, and third-party notices are retained. DUO-specific branding and changes are maintained in this repository.

This project is distributed under **GNU GPL v3.0**. See [LICENSE](LICENSE). Third-party dependencies and assets may have separate licenses.

---

<div align="center">

**Made for a cleaner media experience. Built with care.**

[⬆ Back to top](#duo-tube)

</div>
