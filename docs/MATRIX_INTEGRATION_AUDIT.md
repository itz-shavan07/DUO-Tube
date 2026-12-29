# DUO Tube — Matrix Integration Audit

**Branch:** feature/matrix-private-chat  
**Base:** main  
**Scope:** Hybrid UI, full Matrix feature target  
**Status:** Bootstrap only; no Matrix network client is claimed as implemented.

## Existing project constraints

- Android application module: `:app`
- Existing convention plugins: `quicktube.android.library` and `quicktube.android.library.compose`
- Gradle version catalog: `gradle/libs.versions.toml`
- Kotlin plugin version observed on main: `2.4.10`
- AGP observed on main: `9.5.3`
- Application namespace: `com.edureminder.quicktube`
- Application ID: `com.savan5685k.duo`
- Existing Application class: `QuickTubeApplication`
- Existing main navigation: Compose Navigation in `AppNavHost`
- Existing ABI filters: `arm64-v8a`, `armeabi-v7a`

## Initial integration decision

A separate Android library module `:chat-matrix` is added using DUO's existing Compose library convention plugin. The app depends on the module, but no existing feature route, Application lifecycle, settings model, or manifest component is changed in this bootstrap commit.

## Matrix SDK compatibility gate

The official Android binding artifact is:

`org.matrix.rustcomponents:sdk-android`

Maven Central currently lists release `2026.12.22` (as checked on 2026-12-29). Its published metadata reports Kotlin standard library `2.5.0`, while DUO's current version catalog uses Kotlin `2.4.10`.

Do not blindly add this artifact or upgrade Kotlin project-wide. First verify:
1. Whether the selected SDK release is binary/source compatible with the project's Kotlin/AGP toolchain.
2. Whether its Gradle metadata resolves safely alongside DUO's dependency graph.
3. Which native ABIs are packaged in the AAR and whether both DUO ABIs are present.
4. Actual AAR download size, merged native library size, APK/AAB delta and R8 behavior.
5. Exact public Kotlin API surface for login, session restoration, sync, rooms, timelines, crypto, verification and media.

A previous published SDK AAR listing was approximately 100 MB. Treat this as a material app-size risk, not as an exact size claim for every release.

## Features that require separate validation

- Matrix E2EE and device verification must use SDK-supported crypto APIs.
- Push notifications require homeserver/push-gateway configuration; an Android notification class alone does not provide Matrix push delivery.
- MatrixRTC/Element Call requires a separate compatibility and infrastructure audit, including WebRTC, signaling and TURN. Do not claim calls complete from the base SDK dependency alone.
- The 4-tap gesture must only request an authenticated, confirmed reset. It must never directly delete data.
- Matrix reset must be scoped to a dedicated Matrix-owned storage directory and session store.
- `FLAG_SECURE` protects the chat Activity window only; it is not protection against external cameras.

## Bootstrap implementation

- Added `:chat-matrix` to settings.
- Added the app's project dependency on `:chat-matrix`.
- Added a Compose Android library module using the existing DUO convention plugin.
- Added a pure Kotlin gesture classifier with tests.
- Added a dedicated Activity window privacy helper.
- Did not add a Matrix SDK artifact pending the compatibility and size gate.
- Did not modify YouTube, downloads, browser, status saver, player, settings UI, or the Application class.

## Required next steps

1. Run the project's Gradle wrapper on a clean checkout of this branch.
2. Fix any module bootstrap issues without unrelated dependency upgrades.
3. Inspect SDK source/examples for the exact selected release.
4. Prototype SDK resolution and ABI/size impact in this isolated module.
5. Only then implement the real Matrix client/session/repository layer.
