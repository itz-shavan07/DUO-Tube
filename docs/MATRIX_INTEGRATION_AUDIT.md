# DUO Tube — Matrix Integration

**Branch:** feature/matrix-private-chat  
**Base:** main  
**UI strategy:** Hybrid — DUO navigation and theme, Matrix SDK-backed chat screens  
**Matrix SDK:** org.matrix.rustcomponents:sdk-android:26.11.17

## Implemented in this stage

- Registered a dedicated `:chat-matrix` Android library module.
- Added the official Matrix Rust SDK Android binding.
- Integrated Matrix account sign-in with homeserver URL, Matrix ID/username and password.
- Restores an existing session on launch of the Matrix screen.
- Persists the SDK session payload encrypted with an AES-GCM key held by Android Keystore. The password is not stored.
- Starts the Matrix SDK SyncService and loads joined rooms.
- Opens room timelines, displays text events, and sends Markdown/plain-text messages through the SDK.
- Adds generic file attachments through the SDK send queue, with a system file picker, streamed copy to app cache, upload completion handling, and temporary-file cleanup. The current UI caps selected attachments at 100 MB.
- Enables SDK cross-signing and backup setup on newly created clients.
- Adds SDK-backed recovery-key creation, recovery-state display, and key-based restore controls. Recovery keys are shown in the UI but are not persisted by DUO.
- Adds SDK session verification controller integration with incoming-request acceptance, SAS display, explicit user confirmation, and cancellation controls.
- Adds a Private Chat entry to DUO Settings and a typed navigation destination.
- Adds a four-tap classifier test suite and a window privacy helper from the earlier bootstrap.

## SDK and compatibility

The integration pins SDK 26.11.17, matching the SDK release train used by the selected Element X fork around its current source snapshot. The latest SDK release at the time of this work is 2026.12.22 and publishes Kotlin stdlib 2.5.0; DUO is being aligned to Kotlin 2.4.21 to match the chosen 26.11.x line instead of taking a cross-major/minor toolchain jump.

The SDK's Android artifact is a large native AAR. APK/AAB size, ABI packaging, R8, and Gradle compilation still require a clean Android build and device test; no successful build is claimed here.

## Security notes

- Only HTTPS homeserver URLs are accepted.
- Passwords are held only in UI memory for the sign-in request and cleared after success.
- Access/refresh tokens are stored as an AES-GCM encrypted payload; the AES key is generated and retained by Android Keystore.
- No Matrix tokens or passwords are written to logs.
- The app does not implement a custom encryption layer for message contents; encryption is handled by the Matrix Rust SDK and depends on the room's encryption state.
- A four-tap reset gesture must never delete the account or session without a separate authenticated and confirmed action.
- Logout stops sync, signs out, closes SDK handles, clears encrypted session data, and removes the Matrix-specific local stores.

## Not yet verified / next engineering gates

1. Run `./gradlew :chat-matrix:test :app:assembleDebug` on a clean checkout.
2. Resolve any Kotlin/AGP/SDK metadata or native ABI incompatibilities found by Gradle.
3. Test login, session restoration, encrypted and unencrypted rooms, timeline pagination, send queue retries and logout on a real Matrix homeserver.
4. Add and verify interactive device verification and recovery-key setup/recovery UI.
5. Add image/video/audio-specific previews, reactions, threads, push notifications and MatrixRTC/Element Call.
5. Evaluate AGPL-3.0 and any Element commercial-license requirements before distributing copied Element X source or a derivative.
