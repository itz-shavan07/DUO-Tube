# DUO Tube release signing

DUO Tube is derived from QuickTube and uses its own Android signing identity. The release workflow has a configured certificate fingerprint; confirm it against the secure keystore and a successfully signature-verified production APK before treating it as independently validated.

## Workflow-configured fingerprint

`45f117b4c36b2c5c9592a50faa5c572c2415d7b3d25d0f4ea19eda980b5dc88c`

This is the workflow's configured expectation. A successful signed build and certificate verification are required to confirm the actual release identity.

## Required GitHub Actions secrets

- `RELEASE_KEYSTORE_BASE64`
- `RELEASE_KEYSTORE_PASSWORD`
- `RELEASE_KEY_ALIAS`
- `RELEASE_KEY_PASSWORD`

Optional configuration may be used only if the workflow requires it.

## Verification

On a trusted local machine:

```bash
keytool -list -v -keystore <keystore-file> -alias <alias>
apksigner verify --verbose --print-certs <apk-file>
```

Compare SHA-256 fingerprints. Never paste, upload, commit, or disclose keystore material, passwords, private keys, or base64 key contents.

Keep secure backups of the established signing identity. Do not replace the key or edit the fingerprint pin without an update-compatibility and release review.
