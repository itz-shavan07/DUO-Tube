# DUO Tube release-readiness checklist

This checklist is a release review aid, not a claim of independent security or device QA. Check each item only with evidence for the exact commit intended to ship.

## Repository and release automation

- [ ] Confirm the exact `main` SHA intended for release.
- [ ] Confirm `production` matches `main`.
- [ ] Confirm CI passes on that exact SHA.
- [ ] Confirm the Release workflow ran from `main`.
- [ ] Review the release workflow's signed APK and checksum outputs.
- [ ] Verify the release certificate fingerprint against the secure keystore.
- [ ] Confirm the public release is approved and its notes/assets are correct.

## App validation

- [ ] Install, update, reinstall, and uninstall on supported physical devices.
- [ ] Verify package identity and update compatibility.
- [ ] Test permission grant/deny and voice search.
- [ ] Test browser, Status Saver, Gallery, downloads, media playback, background audio, PiP, rotation, and screen-size behavior.
- [ ] Test storage-full, network loss, retry, and error handling.

## Security and privacy review

- [ ] Review WebView JavaScript bridges and origin/navigation exposure.
- [ ] Review cleartext HTTP compatibility and minimize exposure where safe.
- [ ] Review FileProvider paths and narrow them where supported flows permit.
- [ ] Review exported components and MediaSession behavior.
- [ ] Confirm no analytics/crash-reporting SDKs or unintended telemetry.
- [ ] Review permission declarations and runtime requests.
- [ ] Check release artifacts and repository history for secrets.

## Legal and distribution review

- [ ] Preserve GPL-3.0 and upstream QuickTube notices.
- [ ] Review third-party dependencies and assets for license compatibility.
- [ ] Ensure release notes, source, and checksum files are consistent.
- [ ] Confirm the distribution is lawful and respects source-site terms, privacy, and creator rights.

## Evidence record

Record the release commit, workflow run URLs, device model/Android version, test results, certificate verification result, and any accepted limitations. Do not claim readiness without evidence for the required items.
