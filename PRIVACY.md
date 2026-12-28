# Privacy notes

This document describes the app behavior reflected in the repository. It is not a guarantee that every third-party service or website has the same privacy practices.

## Analytics and crash reporting

The current DUO Tube build does not include analytics or crash-reporting SDKs. The analytics abstraction is configured as a no-op. This is based on source/configuration review, not independent network-traffic verification.

## Network activity

Network requests may occur when the user searches, opens websites, requests media information, or uses media-related features. Extraction and media operations may contact the selected website, provider, or third-party service. Those services may process request information according to their own policies.

HTTPS is enforced by default through `network_security_config.xml` (`cleartextTrafficPermitted="false"`, system CAs only). Embedded `yt-dlp` extraction enforces TLS certificate validation (the legacy `--no-check-certificates` flag has been removed). In WebViews, HTTPS pages block mixed-content subresources, WebView SSL errors are cancelled, and the built-in Privacy Shield blocks known third-party ad/tracker domains by default.

## Voice search

Voice search uses Android's system speech-recognition service. Depending on the device and configured provider, recognition may process audio on-device or remotely. DUO Tube does not record or store voice audio. Microphone permission is requested when the user invokes voice search.

## YouTube account connection (optional)

Connecting a Google/YouTube account happens inside a hardened on-device Android `WebView` (`https://accounts.google.com/` / `https://m.youtube.com/`). Session cookies stay inside Android's local `CookieManager`; DUO Tube never sees, reads, or stores account passwords or OAuth client secrets. When account recommendations or channel subscriptions are enabled, DUO Tube derives short-lived `SAPISIDHASH` authorization headers in memory and sends authenticated `youtubei/v1` requests strictly to `https://www.youtube.com`. You can inspect your signed-in status, toggle between your Account Feed and the On-Device feed at any time, or tap **Disconnect** to clear Google/YouTube authentication cookies immediately.

## Connected Music Services (optional)

Connecting a **Spotify** account uses the same hardened on-device Android `WebView` flow as YouTube (`https://accounts.spotify.com/` / `https://open.spotify.com/`), requiring no API key or OAuth client ID. DUO Tube only checks for the presence of Spotify's session cookie (`sp_dc`) to reflect connected status in the UI — it never reads, logs, stores, or transmits passwords or cookie values, and tapping **Disconnect** clears Spotify cookies from `CookieManager` without touching your YouTube login. **YouTube Studio** opens inside the built-in browser reusing your existing signed-in Google/YouTube WebView session. Due to Spotify DRM, Spotify playback remains inside the built-in edge-to-edge Spotify Web view with no raw audio extraction.

Optional build-time API placeholders (`SPOTIFY_CLIENT_ID`, `SPOTIFY_REDIRECT_URI`, `YOUTUBE_API_KEY`) default to empty strings and are never hardcoded.

## Permissions, Vault, backups, and updates

Permissions are requested for relevant features and user actions. Media/gallery access is used for the related media features. `FileProvider` paths are narrowed to user media folders and an isolated update cache directory; private internal storage, databases, DataStore, and Vault files are never exposed.

Vault credentials (4-digit PIN, 3×3 Pattern, Numeric Code, or Alphanumeric Password) plus optional recovery keys and security question answers are hashed locally with pure-JVM PBKDF2-HMAC-SHA256 (with transparent migration from legacy hashes), protected by persistent exponential lockout backoff, biometric-first unlock, cold-start and warm-resume App Lock enforcement, background auto-lock, and `FLAG_SECURE` screenshot/recents blocking. When optional Vault file encryption is enabled, vaulted files up to 24 MB are encrypted at rest using hardware-backed Android Keystore AES-256-GCM (`.duovlt`), and any temporary decrypted playback files are deleted from app cache when the Vault locks. Settings and library metadata exports can also be saved as password-encrypted `.duobak` archives (PBKDF2 + AES-256-GCM) or switched back to unencrypted JSON if chosen by the user.

If an in-app update APK is downloaded from official GitHub Releases (`REQUEST_INSTALL_PACKAGES`), redirects are validated to remain on HTTPS GitHub release hosts, downloads are size-bounded, optional SHA-256 checksums are verified, and the APK signing certificate must match the installed app before launching the system installer.

## Playback controls

The exported `MediaSession` supports external playback controls. Untrusted external controllers are restricted to validated `http`/`https` URIs and cannot inject local `file://` or `content://` URIs or side-loaded stream extras.

## WebView and residual risks

WebView file/content access is explicitly disabled, `intent:` URIs are sanitized (`component`/`selector` stripped, `CATEGORY_BROWSABLE` enforced, own-package targets blocked), and fallback URLs are validated to safe HTTP(S) destinations. WebView JavaScript bridges validate URL schemes and lengths, though bridges and URL/content filtering remain ongoing security-review areas. Users can also enable Private mode in the browser menu to avoid saving browsing history or flushing cookies.

## Data choices and user responsibility

- Review app permissions on your device.
- Avoid entering passwords or sensitive information into websites opened inside the app unless you trust the site.
- Do not share private URLs, media, logs, `.duobak` backup passwords, or credentials in public issue reports.
- Use media features only where you have authorization and where the source's terms and applicable laws permit.

For vulnerability reports, see [SECURITY.md](SECURITY.md). For project code and build details, see [README.md](README.md).
