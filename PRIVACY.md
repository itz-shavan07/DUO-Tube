# Privacy notes

This document describes the app behavior reflected in the repository. It is not a guarantee that every third-party service or website has the same privacy practices.

## Analytics and crash reporting

The current DUO Tube build does not include analytics or crash-reporting SDKs. The analytics abstraction is configured as a no-op. This is based on source/configuration review, not independent network-traffic verification.

## Network activity

Network requests may occur when the user searches, opens websites, requests media information, or uses media-related features. Extraction and media operations may contact the selected website, provider, or third-party service. Those services may process request information according to their own policies.

User-directed HTTP links are supported in relevant browser/downloader flows. HTTPS pages block mixed-content subresources, and WebView SSL errors are cancelled. Global cleartext compatibility and related security trade-offs are documented in the project readiness review.

## Voice search

Voice search uses Android's system speech-recognition service. Depending on the device and configured provider, recognition may process audio on-device or remotely. DUO Tube does not record or store voice audio. Microphone permission is requested when the user invokes voice search.

## Permissions and media

Permissions are requested for relevant features and user actions. Media/gallery access is used for the related media features. The app does not include an in-app APK installer/update permission flow; update information links to the official releases page.

## Playback controls

The exported MediaSession supports external playback controls. Access behavior depends on Android/Media3 controller trust and platform policy.

## WebView and residual risks

WebView JavaScript bridges are used for media-related page processing. These bridges and URL/content filtering are security-review areas. Safe Browsing and relevant WebView restrictions are enabled, but filters cannot reliably classify every image/video or every page behavior hosted by an allowed site.

## Data choices and user responsibility

- Review app permissions on your device.
- Avoid entering passwords or sensitive information into websites opened inside the app unless you trust the site.
- Do not share private URLs, media, logs, or credentials in public issue reports.
- Use media features only where you have authorization and where the source's terms and applicable laws permit.

For vulnerability reports, see [SECURITY.md](SECURITY.md). For project code and build details, see [README.md](README.md).
