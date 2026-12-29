# DUO Tube — Matrix Private Chat Audit & Status

**Branch:** `feature/matrix-private-chat`  
**Pull Request:** #28 (draft) · **Base:** `main`  
**Matrix SDK:** `org.matrix.rustcomponents:sdk-android:26.11.17` (Kotlin `2.4.21`, Coroutines `1.11.0`, AGP `9.5.3`)

## Feature Status Matrix

| Feature | Status | Details |
| :--- | :--- | :--- |
| Dedicated `:chat-matrix` module & Koin DI | COMPLETE AND VERIFIED | Integrated into `settings.gradle.kts`, `app/build.gradle.kts`, `QuickTubeApplication.kt`, `Routes.kt`, `AppNavHost.kt`, and Settings. |
| Matrix login, HTTPS validation & session restore | IMPLEMENTED, TESTING REQUIRED | Enforces HTTPS without userinfo/whitespace/queries (`MatrixValidation.validateHomeserver`); password cleared immediately after sign-in; AES-GCM session stored in Android Keystore; corrupt/invalidated Keystore entries fail safely to sign-in. |
| SyncService, joined rooms, filter & join by ID/alias | IMPLEMENTED, TESTING REQUIRED | Syncs joined rooms, displays E2EE state, member counts, active-call badges, room filter, and validated room ID/alias join. |
| Index-aligned TimelineDiff buffer | COMPLETE AND VERIFIED | `TimelineIndexBuffer` fixes prior index-desync bug when non-message items are present; covered by `TimelineIndexBufferTest`. |
| Text messages, timestamps, edits & send status | IMPLEMENTED, TESTING REQUIRED | Displays sender name, timestamp, edited badge, sending/failed state, redacted & undecryptable states. |
| Rich media messages (Image, Video, Audio, File) | IMPLEMENTED, TESTING REQUIRED | Off-main-thread staging (`Dispatchers.IO`), MIME classification, `BitmapFactory`/`MediaMetadataRetriever` metadata, typed SDK uploads (`sendImage`/`sendVideo`/`sendAudio`/`sendFile`), encrypted downloads via `client.getMediaFile`, thumbnails, fullscreen zoom image viewer, Media3 video & audio playback, retry on failure, safe `MediaStore.Downloads` export, temp cleanup on logout. |
| Emoji reactions | IMPLEMENTED, TESTING REQUIRED | Add/remove own reactions via `timeline.toggleReaction`, counts, highlight own reactions, quick-picker sheet, participants dialog. |
| Replies & threaded conversations | IMPLEMENTED, TESTING REQUIRED | Quoted reply preview, `timeline.sendReply`, thread badge count/preview, dedicated thread timeline via `TimelineFocus.Thread(rootEventId)`. |
| Device verification (SAS) & Recovery key | IMPLEMENTED, TESTING REQUIRED | Verification delegate attached automatically on login/restore (fixes missed incoming requests); accept/decline incoming, outgoing request, SAS emoji+description/decimal comparison, explicit confirm/cancel; recovery key create/restore (never logged or stored). |
| Account & Device Management | IMPLEMENTED, TESTING REQUIRED | Profile summary, verification/recovery state, device list via official `/_matrix/client/v3/devices` HTTPS API (OkHttp, in-memory token only), rename device, remote sign-out confirmation for non-current devices, safe logout + cache wipe. |
| Window privacy (`FLAG_SECURE`) | IMPLEMENTED, TESTING REQUIRED | Applied on entering `MatrixChatScreen` via `enableChatWindowProtection()` and cleanly restored via `restoreChatWindowProtection()` without affecting DUO's global screen-privacy setting. |
| ProGuard / R8 consumer rules | IMPLEMENTED, TESTING REQUIRED | Added explicit `-keep` rules for `org.matrix.rustcomponents.sdk.**`, `uniffi.**`, and `com.sun.jna.**` in `chat-matrix/consumer-rules.pro` (the upstream AAR ships an empty `proguard.txt`). |
| Push notifications (FCM + Matrix Push Gateway) | BLOCKED BY EXTERNAL INFRASTRUCTURE | Repository-side architecture implemented (`MatrixPushManager`: notification channels, Android 13+ permission helper, bounded dedup tracker, deep-link `Intent`, SDK `setPusher`/`deletePusher` hooks). Requires Firebase `google-services.json` and a live HTTPS Matrix Push Gateway (e.g., Sygnal or UnifiedPush). |
| MatrixRTC voice/video calling | BLOCKED BY EXTERNAL INFRASTRUCTURE | Real SDK capability discovery (`discoverRtcTransports`, `isLivekitRtcSupported`), room active-call inspection, `declineCall`, mic/camera permissions, and honest `MatrixCallState` UI implemented. Requires a LiveKit SFU server, JWT token service (MSC4195), homeserver `rtc_foci`, and adding `livekit-android` (intentionally deferred to avoid APK bloat before server infrastructure exists). |

## Critical Bugs Fixed During Audit
1. **`TimelineDiff` index desync:** Replaced eager `mapNotNull` filtering with `TimelineIndexBuffer`, keeping a 1:1 slot list aligned with SDK indices.
2. **Main-thread 100 MB attachment copy:** Moved file staging, size validation, and metadata extraction to `Dispatchers.IO` inside `MatrixMediaManager`.
3. **Missed incoming verification requests:** Verification delegate is now attached immediately on login/restore instead of waiting for the user to initiate an outgoing request.
4. **Empty R8 consumer rules:** Added keep rules for `org.matrix.rustcomponents.sdk.**`, `uniffi.**`, and `com.sun.jna.**`.
5. **Unused `FLAG_SECURE` helper:** Wired `enableChatWindowProtection()` / `restoreChatWindowProtection()` cleanly into `MatrixChatScreen`.
6. **Hardening:** Strict HTTPS homeserver validation (no userinfo, whitespace, control chars, or queries), error-message secret redaction, and safe recovery when Keystore ciphertext is invalidated.

## External Infrastructure Required

### Push Notifications
1. Add your Firebase Android config (`google-services.json`) via CI secret `GOOGLE_SERVICES_JSON` (never commit it).
2. Deploy or select an HTTPS Matrix Push Gateway (e.g., Sygnal or UnifiedPush distributor).
3. Wire FCM token receipt into `MatrixClientRepository.registerPushGateway(gatewayUrl, token)`.

### MatrixRTC Voice / Video Calling
1. Deploy a LiveKit SFU server and MatrixRTC JWT service (MSC4195).
2. Advertise `rtc_foci` in your homeserver's `.well-known/matrix/client`.
3. Add `livekit-android` dependency (note: adds native WebRTC `.so` size per ABI) and connect `MatrixRtcManager` once infrastructure is ready.

## Real-Device QA Procedure (Two Accounts / Devices)
1. Sign in with HTTPS homeserver; force-close and relaunch to confirm encrypted session restoration.
2. Verify `http://` URLs, wrong passwords, and invalid room IDs fail gracefully with zero token/password leaks in Logcat.
3. Send and receive text, image, video, audio, and generic file attachments in both E2EE and unencrypted rooms; test download failure retry and save-to-Downloads.
4. Add/remove reactions, reply to messages, start and reply inside a thread across both devices.
5. Perform incoming and outgoing SAS emoji/decimal device verification; verify confirmation is never automatic.
6. Test device list refresh, device rename, remote sign-out of the second device, and recovery key creation/restore.
7. Confirm screenshots/recents preview are blocked while inside Private Chat and restored properly when returning to DUO media screens.

## Licensing Note
DUO's integration writes clean-room Kotlin/Compose code against the official `org.matrix.rustcomponents:sdk-android` public API. Confirm upstream SDK (Apache-2.0) and any future Element X/Call dependencies (AGPL-3.0) before public distribution.

## Native ABI Size Impact
- `arm64-v8a/libmatrix_sdk_ffi.so`: ~48.0 MB uncompressed
- `armeabi-v7a/libmatrix_sdk_ffi.so`: ~35.3 MB uncompressed
(DUO's `abiFilters` exclude x86/x86_64 from release APKs.)
