# DUO Tube — Visual Refresh Concept (Proposal 01)

**Status:** design proposal only — not merged and not applied to `main`.
**Base audited:** `4c70451bdf7bb927051363b5f0acf13f5950a19b` (main, 2026-12-03).
**Branch:** `design/duo-visual-refresh-concept`

## Design direction: DUO / AURORA

A premium, calm media workspace: editorial typography, cinematic media, precise controls and a distinctive warm-to-cool brand gradient. Avoid cloning YouTube's exact visual identity or confusing users about affiliation.

### Brand system
- Wordmark: **DUO** as the primary mark; **Tube** as the product descriptor.
- Icon concept: a custom interlocking D + play aperture, built as a simple geometric vector. No YouTube play-button silhouette as the whole logo.
- Palette: Ink `#0B1020`, Graphite `#171F32`, Porcelain `#F6F7FB`, Aurora Cyan `#37DCC8`, Electric Indigo `#6675F5`, Coral accent `#FF786F`.
- Dark mode: deep ink surfaces with restrained cyan/indigo light; Light mode: warm porcelain with ink typography.
- Typography: keep bundled Jakarta Sans initially; tune scale/weights and remove inconsistent use of platform default fonts.
- Shape language: 12dp controls, 18dp cards, 28dp hero panels, pill chips. Consistent 4dp spacing grid.

### Navigation proposal
Five primary destinations only:
1. **Discover** — supported web/media discovery and search.
2. **Play** — current playback, queue and playlists.
3. **Downloads** — progress and completed items.
4. **Library** — local media, gallery and saved items.
5. **You** — status tools, history, settings and about.
A small mini-player sits above the dock only while media is active. This consolidates current seven-tab navigation and avoids crowding.

### Screen concepts
- Discover: brand header + universal search/paste field, compact source chips, editorial featured card, recent items in clean two-column/vertical layouts; avoid dense stacked gradients.
- Search: one clear search field, voice action, recent searches, filter chips; accessible loading/empty/error states.
- Player: immersive artwork/video stage, large legible title, thin progress rail, one dominant play/pause control, queue sheet; swipe down collapses to mini-player. Keep the audio/video switch visible and understandable.
- Downloads: segmented Active / Finished / Failed, compact rows with thumbnail, progress, pause/resume and clear storage actions.
- Library: tabs for Videos / Music / Photos / Status, strong empty states, local-first organization.
- You: grouped settings, appearance preview, privacy status and app version/update area.

### Motion language
- Page transitions: 220–280ms fade + 8–12dp directional movement.
- Shared-element feel for media thumbnail expanding into player (only where stable).
- Mini-player collapse/expand: spring with medium damping, no overshoot that hides controls.
- Tab selection: short 160–200ms indicator glide and icon morph.
- Press: subtle 0.97 scale; haptics only on meaningful actions.
- Loading: skeleton shimmer only for remote content; local lists use simple placeholders.
- Respect system reduced-motion / animator duration scale. Avoid perpetual glow, parallax, heavy blur and per-frame recomposition.

### Iconography
- One consistent 24dp rounded-stroke family; 2dp stroke at 24dp; filled variant only for selected state.
- New custom vector app mark; adaptive foreground/background/monochrome variants; splash icon shares same geometry.
- Replace leftover QuickTube / legacy glyph references after approval, not before.

### Accessibility and performance
- Touch targets >= 48dp, scalable text, contrast checked in both themes, content descriptions and selected state semantics.
- Test compact/large screens, gesture navigation, RTL and font scaling.
- Use Compose animation APIs without expensive blur/shadow loops; target stable scrolling on low-memory devices.

## Existing implementation findings
- Project uses Compose/Kotlin Multiplatform modules and a shared design system.
- Existing system already has accent variants, Jakarta font assets and animated floating navigation.
- Existing navigation exposes seven destinations (Download, YouTube, Music, Status, Play, Gallery, Settings); proposal reduces this to five groups.
- Existing player and mini-player are separate Compose screens/components; redesign should preserve controller and playback state rather than rewrite playback logic.

## Rollout plan (after approval)
1. Build a preview-only visual prototype for Discover + Player + bottom navigation.
2. Review screenshots and accessibility/performance.
3. Implement tokens/components in shared design system.
4. Migrate one screen at a time behind a feature flag.
5. CI + screenshot review + device QA; only then propose merge to main.
6. Update icon/splash/assets and documentation last.

## Approval checklist
- [ ] Approve DUO / AURORA visual direction
- [ ] Approve five-tab navigation grouping
- [ ] Approve geometric D + play aperture icon concept
- [ ] Approve motion style and reduced-motion behavior
- [ ] Request adjustments before implementation

**Safety boundary:** no change to main, release signing, package ID, current APK/release pipeline or existing feature behavior as part of this design-only proposal.
