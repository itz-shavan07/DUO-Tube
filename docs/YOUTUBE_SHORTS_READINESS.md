# YouTube & Shorts Clean-Room Research Audit & Readiness

This document records the audit comparing the VidMate static-analysis research archive
(`docs/research/DUO-Tube-vidmate-research.zip`, located on remote branch
`origin/fix/chat-login-music-youtube-player` at commit `2d21f6a` — not present on `main`)
against DUO-Tube (`main` at `65decda`), focusing on reports `11`–`16` and supporting JSON checklists.

> **Clean-room boundary:** Zero VidMate source code, obfuscated identifiers, assets, credentials,
> undocumented private InnerTube endpoints, HTML scraping parsers, dynamic DEX/JAR hotfix loaders,
> package-name spoofing, DRM bypasses, or weakened TLS/WebView configurations were copied or introduced.

## 1. Comparison Matrix

| Area | Research Finding (`11`–`16`) | DUO-Tube Status | Action / Notes |
| --- | --- | --- | --- |
| Strict TLS & Network Security | Enforce system CAs, `cleartextTrafficPermitted="false"`, no trust-all `X509TrustManager` / `HostnameVerifier` | Already implemented | Verified in `app/src/main/res/xml/network_security_config.xml`. |
| Hardened WebView | Disable `allowFileAccess`, `allowContentAccess`, file-URL cross-origin access; `MIXED_CONTENT_NEVER_ALLOW`; Safe Browsing | Already implemented | Verified in `SignInWindow.kt`, `BrowserScreen.kt`, `YouTubeConnectScreen.kt`, `SpotifyConnectScreen.kt`. |
| FileProvider Scoping | Never expose internal app storage or full cache root | Already implemented | Verified in `app/src/main/res/xml/file_paths.xml`. |
| Single-Surface Player Reuse & PiP | Avoid multiple decoders/surfaces; detach cleanly on minimize/background | Already implemented | `VideoPlayerBox.kt` renders a single `PlayerSurface` with `FloatingPlaceholder` during PiP; `MusicVibesFeed.kt` shares one `PlayerController` with `VerticalPager(beyondViewportPageCount = 1)`. |
| `keepScreenOn` & Brightness Cleanup | Bind awake flag to active playback; restore brightness on dispose | Already implemented | Verified in `VideoPlayerBox.kt`. |
| Hardware Volume Stream Binding | Bind `volumeControlStream = STREAM_MUSIC` while active, restore on dispose | **Newly implemented** | Added `BindVolumeStreamEffect()` in `VideoPlayerBox.kt`. |
| In-Memory LRU Details Cache | Bounded ~60-entry LRU cache to prevent redundant fetches on back/forward swipes, with clear support | **Upgraded** | Increased `MediaRepositoryImpl.detailsCache` from `30` to `60` entries; added `size()`, `remove()`, and `clear()` on `LruCache` plus `clearDetailsCache()`. |
| Shared Shorts Classification | Unified heuristic (`isShort` flag, `/shorts/` URL, bounded duration) | **Newly implemented** | Added `Urls.isYouTubeShortsUrl(...)` and `ShortsClassifier` in `core/common`; reused in `NewPipeMediaExtractor.kt`, `WatchHistoryScreen.kt`, and `HomeScreen.kt`. |
| Pagination Deduplication & Empty-Page Cap | Deduplicate by canonical video ID; cap consecutive duplicate-only/empty pages; prefetch threshold `5` | **Newly implemented** | Added `FeedPaginationGuard` in `core/common`; wired into `HomeViewModel.kt`, `YouTubeSearchViewModel`, and `ListPageViewModel.kt`; updated `OnNearEnd` default `buffer` to `5` and replaced duplicate `snapshotFlow` in `YouTubeSearch.kt`. |
| Transient HTTP Retry & Backoff | Bounded exponential backoff on transient failures; never retry auth/404/410/429 captcha | **Upgraded** | Added `RetryBackoff` in `core/common`; wired into `PlaybackService.kt` retry policy (401/403/404/410/429 fail fast to allow clean recovery instead of hammering servers). |
| User-Safe Feed Errors | Never leak raw exception/IO strings in feed/search UI | **Upgraded** | Added `FeedErrors.friendly(...)` in `core/common`; wired into `HomeViewModel.kt`, `YouTubeSearchViewModel`, and `ListPageViewModel.kt`. |
| Dual Feed Separation | Exclude Shorts and live streams from regular "For you" and Subscriptions feeds | Already implemented | Verified in `ForYouFeed.kt` and `Subscriptions.kt`. |
| 34 Undocumented InnerTube Endpoints / HTML Scraping | Present in VidMate (`reel_watch_sequence`, `ytInitial*`, etc.) | **Excluded** | Intentionally not implemented for legal/ToS/security reasons. |
| Dynamic JAR/DEX Loading (`DexClassLoader`) | Present in VidMate plugin architecture | **Excluded** | Intentionally not implemented (supply-chain / RCE risk). |
| Proprietary `.ENCRYPT_VIDEO_SUFFIX` / Spoofing | Present in VidMate | **Excluded** | Intentionally not implemented; DUO-Tube uses standard Android Keystore / AES-GCM encryption for its own Vault & backups. |

## 2. Production-Readiness Decisions Still Required (Report 16 §2)

1. **YouTube Data API v3 Quota Budget:** If migrating discovery/search from NewPipe extraction to official YouTube Data API v3, define daily quota allocations and caching TTLs (e.g., `search.list` costs 100 units vs `videos.list` 1 unit).
2. **OAuth Scope Decision:** Decide whether official Google/YouTube OAuth sign-in is required for write actions (likes, comments, subscriptions) and prepare Play Console / OAuth consent verification.
3. **YouTube IFrame Player API ToS Review:** If adopting an official embedded IFrame player for playback compliance, ensure no overlay obstructs player chrome or controls and respect background playback rules.
4. **Device / OS Compatibility Matrix:** Verify edge-to-edge insets (Android 15/16), foldables/tablets, WebView availability fallback (`MissingWebViewPackageException`), and rotation/PiP transitions on physical devices.
5. **Shorts Classification Rules:** Maintain `ShortsClassifier` thresholds as YouTube adjusts maximum Shorts length (currently `60s` default, `180s` for Shorts search filtering).
6. **Observability & Real-Device Testing:** Run physical-device checks for `RecyclerView`/`LazyVerticalGrid` pagination, `VerticalPager` swipe stability, rotation/backgrounding, memory/LeakCanary profiling, and non-PII diagnostics.
7. **Secrets & Release Hardening:** Keep API keys/signing credentials strictly in GitHub Actions secrets and restrict any future Cloud Console API keys by package name (`com.savan5685k.duo`) and SHA-1 fingerprint.

## 3. Remaining Known Note

- `docs/research/DUO-Tube-vidmate-research.zip` is currently stored on `origin/fix/chat-login-music-youtube-player` (`2d21f6a`), not on `main`.
- Existing `YouTubeInnerTubeClient.kt` (optional authenticated account feed using user's on-device WebView session) was left untouched to avoid regressing connected-account recommendations; no new undocumented endpoints were added.
