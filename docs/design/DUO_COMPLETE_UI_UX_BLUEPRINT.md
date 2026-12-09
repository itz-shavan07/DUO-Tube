# DUO Tube — Complete Product UI/UX Blueprint
**Edition:** AURORA / Full-scope proposal 02  
**Status:** Review proposal. No production UI, main branch, APK, package ID or release workflow changed.  
**Branch:** `design/duo-visual-refresh-concept`  
**Reviewed main baseline:** `4c70451bdf7bb927051363b5f0acf13f5950a19b`  
**User-selected direction:** AURORA; five primary destinations; rich motion; adaptive system theme.

---

## 0. Product design principles
1. **One product, one visual language:** every screen, dialog, sheet, notification preview and empty state uses the same DUO identity.
2. **Content first:** media thumbnails and playback controls take priority over decoration.
3. **Predictable actions:** one primary action per screen; destructive actions are clearly separated and confirmed.
4. **Local-first clarity:** make it obvious what is on-device, downloading, streaming or opening externally.
5. **Fast on ordinary phones:** no mandatory heavy blur, parallax, looping particles or expensive compositing.
6. **Accessible by default:** scalable type, strong contrast, 48dp touch targets, screen-reader labels, keyboard and RTL support.
7. **Respect platform rules:** use Android-supported playback, permissions, background and notification behaviors; do not imply unsupported system-wide control.

## 1. Brand identity — DUO AURORA
### Name and voice
- Primary wordmark: **DUO**. Product descriptor: **Tube**.
- Product voice: clear, useful, calm; concise action labels, no exaggerated marketing copy.
- Do not imitate YouTube's exact logo, red play-button identity, proprietary iconography or claim affiliation.

### Logo family
- Primary app mark: custom interlocking D + play-aperture geometry.
- Horizontal wordmark: symbol + DUO; compact mark for app icon and notification.
- Required exports: editable SVG master; Android vector/adaptive icon layers; monochrome themed icon; splash asset; desktop PNG/ICO generated from the same master.
- Safe area: 18% icon canvas; verify at launcher, notification, settings and splash sizes.
- Icon must remain recognizable in monochrome and at 24dp. No fine details or text inside the launcher icon.

### Colour tokens
| Token | Value | Use |
|---|---|---|
| Aurora Ink | `#0B1020` | dark background |
| Graphite | `#171F32` | elevated dark surface |
| Porcelain | `#F6F7FB` | light background |
| Aurora Cyan | `#37DCC8` | primary action / focus |
| Electric Indigo | `#6675F5` | secondary accent |
| Coral | `#FF786F` | warning / destructive context only |
| Muted Slate | `#8792A8` | secondary text |

- Gradient is a brand accent, not a default fill for every card or button.
- Adaptive theme follows system Light/Dark; manual Light, Dark and AMOLED override remains available.
- Dynamic wallpaper colour can be an optional setting, off by default if it weakens DUO brand consistency.
- Verify WCAG contrast for text and meaningful controls; never encode status by colour alone.

### Typography
- Retain bundled Jakarta Sans initially to avoid font downloads and platform inconsistency.
- Define semantic roles: Display, ScreenTitle, SectionTitle, CardTitle, Body, Supporting, Label, Numeric.
- Use tabular numerals for progress, duration, size and speed.
- Respect Android font scaling; avoid fixed-height text containers.

### Shape, elevation and spacing
- 4dp base spacing grid; screen gutters 20dp compact / 24dp expanded.
- Controls 12dp radius; standard cards 18dp; hero media 24–28dp; pills fully rounded.
- Use tonal surface elevation before shadows. Avoid nested cards inside cards.
- Standard icon size 24dp; compact 20dp; hero controls 28–32dp.

## 2. Information architecture — five primary destinations
1. **Discover** — Home discovery, search entry, supported sites, quick link/paste.
2. **Play** — active player, queue, playlists and playback modes.
3. **Downloads** — active, queued, completed, failed and bulk jobs.
4. **Library** — downloaded media, local gallery, albums, saved items and history.
5. **You** — status tools, browser history/bookmarks, privacy, appearance, player preferences, language and About.

### Navigation rules
- The persistent bottom dock contains only these five top-level destinations.
- A mini-player appears above the dock only while media is active; it must not cover system navigation or primary content.
- Deep routes (video, channel, playlist, album, editor, browser, settings detail, recycle bin, vault, large files, app manager) remain stack destinations, not extra dock tabs.
- Preserve current route/deep-link semantics and back-stack behavior during redesign.
- Selected state uses icon fill/morph + short label; unselected icons remain legible.
- Large-screen layouts may use a navigation rail; desktop may use a sidebar. Do not stretch phone layouts across tablets.

## 3. Complete screen inventory and design requirements
### A. First launch and global shell
- Splash: matching vector brand mark, system splash-compatible; no fake long loading screen.
- First-run introduction: 2–3 concise panels explaining Discover, downloads and local library; skip always visible.
- Permission education appears only immediately before the feature that needs it; request runtime permission only after explanation and user action.
- Global shell: safe insets, edge-to-edge layout, stable top bars, five-tab dock, mini-player and consistent snackbar/toast pattern.
- Clipboard link card: clear source/action, dismiss gesture and explicit open/download action; never auto-navigate without a clear user-triggered intent.

### B. Discover / Home
- Top: compact DUO brand header, profile/You entry and search/paste field.
- Search field supports text, URL paste, clear, voice and submit.
- Source chips: only supported/approved sources; selected state clear.
- Content groups: Continue watching, recent, suggested/trending only when configured, music and shortcuts.
- Cards: image ratio appropriate to media, readable title, source/domain, duration and overflow actions.
- Loading: content-shaped skeleton; empty: explain how to start; error: retry and useful reason.
- Pull-to-refresh only where refresh is meaningful; preserve scroll position when switching tabs.

### C. Search and voice
- Dedicated search screen with autofocus only when navigated from an explicit search action.
- Search history with per-item remove and clear-all confirmation.
- Suggestions, hot searches and quick websites visually separated.
- URL detection offers Open or Download as distinct actions; do not silently treat arbitrary text as a URL.
- Voice control states: idle, permission needed, listening, processing, success, no speech, unavailable and error.
- Auto/English/Hindi voice modes exposed with a clear current mode; append recognized text without overwriting existing query.
- Show microphone active animation only while actually listening; cancel is always available.
- Safe-search block messages should be calm, non-shaming and explain the restriction.

### D. Video feed, video details and channel/playlist
- Video card: thumbnail, duration, title, creator/source, secondary metadata and overflow menu.
- Detail page: immediate placeholder using tapped card metadata, then resolved data; loading, unavailable, unsupported and network error states.
- Channel/playlist: clear header, count, sort/filter, list/grid toggle where appropriate.
- Watch history: resume position, remove one, clear history and empty state.
- Subscriptions/local playlists: clearly label locally stored data if not synced to an account.

### E. Player — video
- Full-bleed video stage with controls that fade only after inactivity; tap restores controls.
- Primary play/pause, scrubber, elapsed/remaining time, volume, captions, speed, quality and orientation controls grouped by frequency.
- Gesture hints available on first use and re-openable; gestures must not conflict with Android back/system edge gestures.
- Queue and related media in a bottom sheet with clear current item.
- Collapse gesture to mini-player; expand returns to exact playback position and state.
- PiP availability and behavior must match Android platform/device support.
- Error overlay distinguishes network, source unavailable, unsupported format and playback failure with retry/back action.

### F. Player — audio-only and music
- Artwork-led Now Playing with stable artwork fallback, title, source and queue.
- Prominent play/pause, previous/next, seek, repeat/shuffle and queue.
- Audio/video mode switch must clearly say what changes; switching back restores video position.
- Sleep timer with remaining-time display and cancel.
- Background playback status reflected in media notification/lock-screen controls where platform permits.
- Avoid claiming background playback for sources/platforms where it is not supported.

### G. Mini-player and queue
- Compact state: thumbnail/art, title, play/pause, close.
- Expanded state: artwork, queue, seek and return-to-player.
- Swipe down/collapse gesture is reversible and never destroys playback.
- Dismiss stops playback only after a clear action/confirmation if a queue is active.
- Handle audio focus, headset disconnect, interruptions, process recreation and stale media.

### H. Downloads
- Tabs/filters: Queued, Downloading, Completed, Failed.
- Each row: thumbnail, title, selected format/quality, progress, speed, size and state.
- Actions: pause/resume, retry, cancel, rename, share/open, delete; destructive actions confirmed.
- Bulk download: source count, valid/blocked/duplicate items, per-item progress and aggregate progress.
- Download sheet: format, resolution, file size, audio-only, subtitles/metadata when supported; clearly show unavailable formats.
- Storage destination, low-space warning, network policy and retry states.
- Completed items provide a direct in-app open action and reveal file location when appropriate.
- No misleading progress or fake completion state.

### I. Library and saved media
- Overview: downloaded videos, music, saved items, watch history and playlists.
- Sort: newest, name, size, duration; search and multi-select.
- Local/remote distinction visible.
- Missing file state offers rescan/remove from list, not a broken open action.
- Empty library explains how to download/import media.

### J. Gallery and media viewer
- Album overview with Photos, Videos and Audio categories; local DUO folder shown only when present/created.
- Grid/list layout, date grouping, selection toolbar, sort and search.
- Viewer: edge-to-edge image/video, pinch zoom, swipe between items, hide/show chrome.
- Photo actions: share, details, delete, edit, collage; confirm destructive actions.
- Video opens in DUO player; audio opens in audio player.
- Editor: crop/rotate, adjustments, text/decor, undo/redo and export status; no destructive overwrite without confirmation.
- Permission-denied and limited-photo access states explain how to grant access.

### K. Status tools
- Clear entry point and supported media types.
- Status list with source/owner label only when reliable metadata exists; never infer identity from filenames or folder names.
- Viewer: image/video, playback controls, close, next/previous and safe in-app lifecycle.
- Save action indicates destination and result; permission and storage failures explained.
- No fabricated owner names or unsupported status extraction claims.

### L. Browser and supported sites
- Address/search field with clear, paste and voice actions.
- Loading progress, secure-connection indicator, back/forward, reload, bookmarks and history.
- Download action only when supported media is detected; show detection state and unsupported reason.
- Safe browsing and blocked content state; SSL/certificate errors must never offer unsafe bypass.
- Site list uses consistent favicons/brand tiles; only supported destinations appear.
- Browser toolbar adapts when keyboard is open and on small screens.

### M. You / settings hub
- Group settings by: Appearance, Playback, Downloads, Notifications, Privacy & Safety, Storage, Language, About.
- Every setting includes current value and concise explanation; advanced settings collapsed.
- Appearance: adaptive/system, light, dark, AMOLED; accent preview; animation intensity; dynamic colour optional.
- Playback: default quality, speed, captions, orientation, background behavior and gesture preferences.
- Downloads: destination, Wi-Fi/mobile policy, concurrent jobs and notifications.
- Notifications: download progress/completion and playback controls.
- Privacy: clipboard behavior, history controls, safe browsing explanation, outbound data disclosure.
- Storage: folder, usage, cache, large files, recycle bin and cleanup preview.
- Language: system/default and available translations with preview.
- About: app version, open-source licenses, privacy policy, changelog and check-for-update status.

### N. Utility routes already present in navigation
Design consistent destinations for: Recycle Bin, Deleted History, Status Saver, Vault, Large Files, App Manager, Storage Cleaner, Browser History, Bookmarks, How-to guides, Local Playlists, Bulk Jobs, Subscriptions, Saved Videos, Download Settings, Player Settings, Notification Settings, Theme Settings, Language and About.
Each route needs a defined title, primary action, empty/loading/error state, back behavior and destructive-action handling. Do not hide these functions simply because they are not top-level tabs.

## 4. Component library
- App bars: compact, large-title, search, player overlay.
- Buttons: primary, tonal, outline, text, icon-only, destructive.
- Fields: search, URL, standard text, numeric/time.
- Media cards: landscape, portrait, compact row, audio row, album tile.
- Navigation: bottom dock, rail, selected/unselected icon.
- Progress: linear, circular, indeterminate; never use animation as the only progress signal.
- Sheets: download options, queue, filters, item actions, sort, details.
- Feedback: snackbar, inline error, empty state, permission education, confirmation dialog.
- Skeletons: media card, list row, player artwork.
- All components define enabled, disabled, pressed, focused, selected, loading and error states as relevant.

## 5. Motion specification — rich, controlled
- Page transition: 220–280ms fade + 8–12dp directional shift.
- Shared media transition: thumbnail-to-player only if stable item identity is available.
- Dock: 180ms indicator glide, selected icon morph; no bounce on every navigation.
- Mini-player: spring expand/collapse with medium damping; no overshoot hiding controls.
- Sheet: platform-consistent spring; drag handle and clear dismiss affordance.
- Press: 0.98 scale or tonal change, 90–130ms.
- Listening: animated waveform only during active recognition.
- Download: determinate progress; subtle completion confirmation.
- Respect system animator duration scale and reduced-motion preference; offer Off / Subtle / Rich.
- No perpetual glow, flashing, excessive parallax, mandatory haptics or heavy blur.

## 6. Responsive and device behavior
- Compact phones: one-column feed, bottom dock, full-screen player.
- Large phones/foldables: wider content max-width, two-column media grid where useful, preserve one-hand controls.
- Tablets: navigation rail, two-pane library/detail, adaptive grid.
- Desktop: sidebar, keyboard shortcuts, resizable player and content column.
- Landscape: player-first; other screens use available width without stretching text lines.
- Test gesture navigation and three-button navigation, cutouts, edge-to-edge and keyboard/IME insets.

## 7. Accessibility and localization
- Minimum 48dp interactive targets; visible focus ring; semantic labels and selected state.
- Contrast audit for text, icons, progress and disabled controls in every theme.
- TalkBack order follows visual reading order; announce progress/state changes without excessive chatter.
- Support font scale, Hindi and English strings, long translated labels, RTL and Unicode.
- Avoid embedding text in raster icons or images.
- Captions and audio controls remain discoverable and accessible.

## 8. Performance, privacy and platform boundaries
- Lazy lists with stable keys; thumbnail loading/caching; no expensive work on main thread.
- Motion must not block scroll or playback; monitor frame jank and memory.
- No new analytics/telemetry introduced by the redesign.
- Clipboard is read only in a user-understandable context; no silent background polling.
- Ask permissions at point of use and support denial/revocation gracefully.
- Preserve existing safe browsing, adult-content filtering, privacy and local-storage behaviors.
- Do not promise that UI can bypass third-party service terms, DRM, platform restrictions or iOS/Android background limits.

## 9. Quality gates and acceptance criteria
### Visual QA
- Screenshots for every top-level tab and all critical deep routes in light/dark/adaptive modes.
- Compare compact, large-font and landscape layouts.
- No clipping, overflow, inconsistent gutters, unlabelled icon buttons or accidental nested card surfaces.

### Functional QA
- Navigation/back stack, deep links, clipboard action, voice states, download lifecycle, player/audio switch, queue, mini-player, PiP, gallery viewer, status viewer, editor, settings persistence and update flow.
- Rotation/process recreation and interrupted network/storage/permission cases.
- No feature removal without explicit decision and migration plan.

### Accessibility QA
- TalkBack, keyboard/focus, font scaling, contrast, touch targets, reduced motion and Hindi strings.

### Engineering QA
- Unit tests for state reducers/controllers and navigation mapping.
- Screenshot/golden tests for key screens where supported.
- Build all supported targets and run existing tests.
- Device QA on at least one low-memory Android phone and one modern Android phone before release.
- Track unresolved issues explicitly; never label device QA complete without actual device evidence.

## 10. Implementation plan
**Phase 1 — Design foundation:** tokens, type scale, icon family, component states, adaptive navigation prototype.  
**Phase 2 — Core preview:** Discover, Search, Player, mini-player and five-tab shell.  
**Phase 3 — Core utility surfaces:** Downloads, Library, Gallery, Browser, Status.  
**Phase 4 — Settings and secondary routes:** You hub, utility routes, empty/error/permission states.  
**Phase 5 — QA:** screenshot review, accessibility, performance, device testing and regression suite.  
**Phase 6 — Release proposal:** only after review approval, prepare a PR to main; preserve package ID, existing data, playback behavior, download engine and signing/release configuration.

## 11. Review and approval record
User-selected preferences received:
- [x] AURORA direction
- [x] Five primary destinations
- [x] Rich animations
- [x] Adaptive system theme

Still requires visual review:
- [ ] App icon and wordmark
- [ ] Discover/home screen
- [ ] Player and mini-player
- [ ] Downloads and Library
- [ ] Gallery and Status
- [ ] Settings / You hub
- [ ] Motion examples and reduced-motion behavior
- [ ] Full screen inventory and component states

**Non-negotiable boundary:** this branch is a design workspace. Nothing here is merged to main, installed into the release APK or treated as a final visual decision until the user approves the actual screen previews.
