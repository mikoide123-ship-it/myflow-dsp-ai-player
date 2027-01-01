# MyFlow — Native Android Hi-Fi Player & 3D Audio-Reactive Visualizer

![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203%20OLED-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Media3](https://img.shields.io/badge/AndroidX-Media3%201.5.1-3DDC84?style=flat-square&logo=android&logoColor=white)
![AGP](https://img.shields.io/badge/AGP-9.1.1-0B0B0E?style=flat-square)
![API](https://img.shields.io/badge/Android-Min%2024%20%7C%20Target%2036-0D0E12?style=flat-square)
![CI](https://img.shields.io/badge/CI-GitHub%20Actions-2088FF?style=flat-square&logo=githubactions&logoColor=white)

> **ES:** **MyFlow** es un reproductor de música **nativo para Android** (Kotlin + Jetpack Compose + Material 3 sobre negro puro OLED `#000000`) con motor **DSP Zero-GC** (telemetría de 10 bandas y crossover de 3 bandas), visualizador 3D **`LaserMeshVisualizer` ("Antigravity")**, reproducción híbrida (**Media3 / ExoPlayer** local + **Audius REST API v1**) y asistente acústico **Viernes AI** (`gemini-4-hydrogen`).
>
> **EN:** **MyFlow** is a **native Android** music player (Kotlin + Jetpack Compose + pure OLED `#000000` Material 3) featuring a **Zero-GC DSP engine** (10-band telemetry & 3-band crossover), the **`LaserMeshVisualizer` ("Antigravity")** 3D sculpture, hybrid **Media3 / ExoPlayer** playback (local + **Audius REST API v1**), and the **Viernes AI** acoustic assistant (`gemini-4-hydrogen`).

> **Package / Signing Note:** `app/build.gradle.kts` currently declares `applicationId = "com.aistudio.promusic.kxmpzq"` (`versionName = "1.0"`, `versionCode = 1`). Before public production rollout as `com.albertrt.rtmusic`, update `applicationId`, `benchmark/src/main/AndroidManifest.xml`, and `TARGET_PACKAGE` in `MyFlowMacrobenchmark.kt` together.

---

## Core Capabilities / Características Principales

- **Obsidian Monolith & Gemini 4 OLED UI:** Pure `#000000` canvas, `#0B0B0E` cards, `#141419` tracks, `0.75.dp` hairlines, Gemini 4 periwinkle/iris accents (`#90B8FF` / `#9B72CB` / `#D96570`), animated `WelcomeScreen` (60–120 FPS), editorial home carousels (*Álbumes para ti*, *Mis mixes*, *Likes recientes*, *Música por género*), 5-icon bottom bar (`Inicio · Buscar · Player · Sonido · Viernes`), and a Google Play Original developer spec card.
- **Zero-GC 3D Visualizer (`LaserMeshVisualizer` — "Antigravity"):** Pre-allocated `FloatArray` buffers (zero per-frame heap allocations in `Canvas`).
  - **Outer Wave (Bass, 27–120 Hz):** Deep indigo rest → electric cyan (`#00F0FF`) & white optical strobe + Z-depth pulse.
  - **Mid Wave (Mids, 250 Hz–2 kHz):** Soft violet (`#8C50C8`) ↔ coral pastel (`#FF78A0`) driven by acoustic energy.
  - **Inner Core (Highs, 4–16 kHz):** Glacial white-blue (`#B4DCFF`) micro-filaments + circular bokeh shimmer with `f/2.8` DoF and obsidian floor reflection (`0.35` intensity).
- **Real-Time DSP Engine (`ImmersiveDspAudioProcessor`):** 10-band parametric EQ (`31 Hz – 16 kHz`, `±12 dB`), Auto Pre-Amp (`-12 dB` to `+6 dB`), THX 360° spatializer, Epicenter sub-bass boost, soft-knee limiter, and 3-band biquad analysis (`meterBassLpf`, `meterMidBpf`, `meterTrebleHpf`).
- **Hybrid Playback (Media3 1.5.1):** Local `MediaStore` library (FLAC, WAV, MP3, AAC) + Audius API v1 streaming (`Retrofit 2.12.0`, `Moshi 1.15.2`, `OkHttp 4.10.0`).
- **Viernes AI & Security Status:**
  - *Current (`v1.0.0-internal`):* `GeminiAudioAgentService` connects to Google Generative Language API `v1beta` (`gemini-4-hydrogen` with Function Calling) via `OkHttpClient`, using a BYOK key stored locally in DataStore or `BuildConfig`.
  - *Production Hardening (Prepared):* **Firebase AI Logic (`firebase-ai`) + App Check** dependencies are staged in `gradle/libs.versions.toml` / commented in `app/build.gradle.kts`, with R8 keep rules already configured in `app/proguard-rules.pro` for safe migration prior to public launch.

---

## MAD Architecture / Arquitectura MAD

```mermaid
flowchart TD
    UI["Jetpack Compose UI (Material 3 OLED)\nWelcomeScreen · LibraryScreen · NowPlayingScreen\nAudioStudioScreen · ViernesScreen · AjustesYAcercaSheet"]
    VM["ProMusicViewModel\nStateFlow<ProMusicUiState> (UDF)"]
    REPO["MusicRepository & AudiusRepository\nRetrofit 2.12 + Moshi + OkHttp"]
    ROOM["Room Database\nPlaylists · Favorites · Tags · Custom EQ"]
    DS["Preferences DataStore\nDSP Settings · Laser Prefs · Device Profiles · BYOK Key"]
    DSP["DspController & ImmersiveDspAudioProcessor\nZero-GC 10-Band EQ + 3-Band Telemetry"]
    M3["Media3 / ExoPlayer\nProMusicPlaybackService (MediaSessionService)"]
    AI["Viernes AI (GeminiAudioAgentService)\nFunction Calling -> EQ / Streaming / Hybrid Queue"]
    GFX["LaserMeshVisualizer\n3D Antigravity Sculpture (Zero-GC Canvas)"]

    UI <-->|"Events / StateFlow"| VM
    VM --> REPO
    VM --> ROOM
    VM --> DS
    VM --> AI
    VM <--> DSP
    DSP --> M3
    DSP -.->|"Bass/Mid/High Telemetry"| GFX
    REPO --> M3
    AI -->|"Tool Calls"| VM
```

---

## Build, Testing & CI / Compilación, Pruebas y CI

### Local Debug Build
```bash
./gradlew :app:assembleDebug --no-daemon
```

### Unit & Compose UI Tests (Robolectric + `createComposeRule`)
```bash
./gradlew :app:testDebugUnitTest --no-daemon
```
Key test suites in `app/src/test/java/com/example/`:
- `MyFlowStateAndLaserUnitTest.kt` — EQ band clamping (`-1200..1200` mb), invalid index guard, presets, `preAmpDb` sanitization, laser preference clamping, and `LaserAudioReactiveEngine` strobe/settle behavior.
- `AjustesYAcercaSheetUiTest.kt` — Compose UI navigation across `Audio`, `Láser`, and `Acerca` tabs.
- `DspEngineAndPresetsTest.kt`, `DspControlScreenUiTest.kt`, `LocalPlaybackCoreTest.kt`, `ObsidianPlayerUiTest.kt`, `AudiusDirectStreamingTest.kt`, `AudiusStreamingUiTest.kt`.

### GitHub Actions CI
- Workflow: [`.github/workflows/android-ci.yml`](.github/workflows/android-ci.yml)
- Runs `./gradlew :app:testDebugUnitTest --no-daemon` on every `push` and `pull_request` to `main` (JDK 17 Temurin + Gradle cache).

### Release `.aab` (R8 + Resource Shrinking) & Perfetto / Macrobenchmark
- **Release config:** `isMinifyEnabled = true`, `isShrinkResources = true`, production keep rules in `app/proguard-rules.pro`.
- **Signed App Bundle (Google Play Internal Testing):**
  ```bash
  export KEYSTORE_PATH="$PWD/my-upload-key.jks"
  export STORE_PASSWORD="YOUR_STORE_PASSWORD"
  export KEY_PASSWORD="YOUR_KEY_PASSWORD"
  ./gradlew :app:bundleRelease --no-daemon
  ```
  - Output: `app/build/outputs/bundle/release/app-release.aab`
  - R8 mapping: `app/build/outputs/mapping/release/mapping.txt`
- **Macrobenchmark (physical device):**
  ```bash
  ./gradlew :benchmark:connectedBenchmarkAndroidTest --no-daemon
  ```
  - Runs `MyFlowMacrobenchmark` (`coldStartup`, `playerAndLaserFrameTiming`) against the profileable `benchmark` variant (`app/src/benchmark/AndroidManifest.xml`).
  - Open generated `.perfetto-trace` files in [ui.perfetto.dev](https://ui.perfetto.dev).

---

## Security / API Key Configuration (BYOK)

1. **Local build (`local.properties` or `.env`, git-ignored):**
   ```properties
   GEMINI_API_KEY=your_google_ai_studio_key
   ```
2. **Runtime (recommended for shared APKs):** Enter your personal key inside the app under **`⋮` → Ajustes → Audio → Gemini API Key (Viernes AI)** (stored locally in DataStore; overrides `BuildConfig`).
3. **Production checklist:** See [`docs/PLAY_STORE_CHECKLIST.md`](docs/PLAY_STORE_CHECKLIST.md) for the migration to Firebase AI Logic + App Check prior to public Play Store release.

---

## Author & Credentials / Autor y Credenciales

**Alberto RT (Jose Alberto Rodríguez Tellez)** — *Agentic AI & Android Developer*  
- LinkedIn: [linkedin.com/in/rt-innovation-studio159](https://www.linkedin.com/in/rt-innovation-studio159)
- Google Skills: [skills.google/public_profiles/48bcf495-a79d-42f1-b27f-d7477cdceb01](https://www.skills.google/public_profiles/48bcf495-a79d-42f1-b27f-d7477cdceb01?locale=es) — **Liga de Bronce · 576 puntos**

### Google Cloud Skills Badges & Acquired Competencies / Insignias y Habilidades Adquiridas

| Badge / Insignia | Date / Fecha | Acquired Skills / Habilidades Adquiridas |
| :--- | :--- | :--- |
| **Agent Fundamentals** (*Conceptos básicos sobre los agentes*) | Ene 1, 2027 | Ciclo del agente (*Perceive, think, act, check*), arquitectura de agentes y capa de **Orquestación** (*Orchestration*) para coordinar modelo, herramientas y prompts |
| **Enterprise Agents and Use Cases** (*Agentes empresariales y casos de uso*) | Ene 1, 2027 | Diseño y evaluación de agentes empresariales, automatización de flujos y casos de uso aplicados |

