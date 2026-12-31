# Changelog

All notable changes to **MyFlow** are documented in this file.
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/).

## [1.0.0-internal] - 2026-12-31

Internal testing release candidate prepared for **Google Play Internal Testing** (`.aab` with R8) and **Perfetto / Macrobenchmark** profiling.

### Added
- **Brand Identity & Launcher Assets:** Renamed user-visible branding from *ProMusic* to **MyFlow** (`strings.xml`, UI copy, spec card) with adaptive and legacy launcher icons (`mdpi`–`xxxhdpi`) on pure OLED black (`#000000`).
- **Animated Welcome Screen (`WelcomeScreen.kt`):** 60–120 FPS OLED glassmorphism hero figure with orbiting harmonic ribbons, central wave pulse, bokeh specks, touch-drag 3D tilt parallax, 3 interactive slides, and deferred audio permission prompt until tapping **INICIAR**.
- **3D Audio-Reactive Visualizer (`LaserMeshVisualizer.kt` — "Antigravity"):** Zero-GC concentric 3-wave sculpture governed strictly by acoustic energy:
  - External Bass wave (`27–120 Hz`): deep indigo rest → electric cyan (`#00F0FF`) + white optical strobe & Z-depth pulse.
  - Middle Midrange wave (`250 Hz–2 kHz`): smooth violet (`#8C50C8`) ↔ coral pastel (`#FF78A0`) modulation.
  - Inner Treble core (`4–16 kHz`): glacial pale blue-white (`#B4DCFF`) micro-filaments & bokeh shimmer.
  - Simulated `f/2.8` depth of field focused on the treble core and wet obsidian floor reflection (`0.35` intensity).
  - 5 selectable topologies (`Auto`, `Antigravity`, `Star Core`, `Orbital Helix`, `Horizon`) persisted in DataStore.
- **Editorial Home & Discovery UI (`LibraryHomeComponents.kt`, `LibraryScreen.kt`):** High-contrast search pill, *Álbumes para ti*, *Mis mixes* (dual-tone local artist/genre mixes), 3-row *Likes recientes* columns, 2-column *Música por género* gradient cards, *Mis Likes* hero header with shuffle action, and 5-tab Gemini 4 bottom navigation (`Inicio · Buscar · Player · Sonido · Viernes`).
- **Obsidian Monolith Settings & Google Play Original Spec Card (`AjustesYAcercaSheet.kt`):** Shared spring sliding tab indicator, fixed crossfade state synchronization (`Apagado | 3s | 4s | 5s`), and **Acerca** tab featuring a vector 4-color Google Play prism logo, real `Build`/`BuildConfig` device metadata, and one-tap spec sheet copy.
- **Release & R8 Hardening (`app/build.gradle.kts`, `app/proguard-rules.pro`):** Enabled `isMinifyEnabled = true` and `isShrinkResources = true` on `release`, added non-debuggable profileable `benchmark` build type (`app/src/benchmark/AndroidManifest.xml`), and added keep rules for `kotlinx.serialization`, Retrofit/Moshi, Room, Media3, Coroutines, Firebase, and Gemini/Vertex AI SDKs.
- **Macrobenchmark Module (`:benchmark`):** Added `MyFlowMacrobenchmark.kt` with `coldStartup` and `playerAndLaserFrameTiming` tests plus `testTagsAsResourceId = true` on the app root.
- **Automated Tests & CI:** Added `MyFlowStateAndLaserUnitTest.kt` (7 unit tests for EQ bounds, presets, pre-amp sanitization, laser clamping, and engine dynamics), `AjustesYAcercaSheetUiTest.kt` (`createComposeRule()` tab navigation), and `.github/workflows/android-ci.yml` running `:app:testDebugUnitTest`.

### Security & Firebase Migration Status
- **Staged / Ready for Migration:** R8 keep rules for **Firebase AI Logic (`firebase-ai`)**, **Firebase App Check**, **Firebase Auth**, **Firestore**, and **Gemini/Vertex AI** are in place in `app/proguard-rules.pro`, and dependency aliases are staged in `gradle/libs.versions.toml` (commented in `app/build.gradle.kts`).
- **Current Runtime Behavior:** `v1.0.0-internal` routes **Viernes AI** through `GeminiAudioAgentService` (OkHttp REST `v1beta`, `gemini-4-hydrogen`) using BYOK API keys stored locally in DataStore or `local.properties` (`BuildConfig`). **Action required before public production:** uncomment and initialize **Firebase AI Logic + App Check** so no raw Gemini API key ships inside client builds.

### Known Notes
- `applicationId` in `app/build.gradle.kts` remains `com.aistudio.promusic.kxmpzq` (preserving existing signing/local data compatibility). Migrating to `com.albertrt.rtmusic` should be done before first public Play Store upload, updating `benchmark/src/main/AndroidManifest.xml` and `MyFlowMacrobenchmark.kt` simultaneously.
