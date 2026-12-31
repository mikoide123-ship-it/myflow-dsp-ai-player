# Google Play Console Checklist — MyFlow (`v1.0.0-internal`)

> **Package Note:** `app/build.gradle.kts` currently uses `applicationId = "com.aistudio.promusic.kxmpzq"` (`minSdk = 24`, `targetSdk = 36`, `versionCode = 1`, `versionName = "1.0"`). If you want the public listing under `com.albertrt.rtmusic`, update `applicationId` **before** creating the first release in Play Console (Google Play does not allow changing the package name after publishing), and also update `TARGET_PACKAGE` in `benchmark/src/main/java/com/example/benchmark/MyFlowMacrobenchmark.kt` and `<queries>` in `benchmark/src/main/AndroidManifest.xml`.

---

## 1. Data Safety Form Draft (based on actual `AndroidManifest.xml` & active SDKs)

### Actual Permissions Declared (`app/src/main/AndroidManifest.xml`)
| Permission | Purpose in MyFlow |
| :--- | :--- |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Stream open audio via Audius REST API v1 and send user prompts to Gemini (`Viernes AI`) |
| `READ_MEDIA_AUDIO` (API 33+) / `READ_EXTERNAL_STORAGE` (maxSdk 32) | Read and play local audio files stored on the user's device |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Continuous background audio playback via Media3 `ProMusicPlaybackService` |
| `WAKE_LOCK` | Prevent CPU sleep interruptions during active audio playback |
| `POST_NOTIFICATIONS` | Display media playback controls notification on Android 13+ |

### Active SDKs in `app/build.gradle.kts`
- **Media3 / ExoPlayer (`1.5.1`)**: Local and HTTP audio playback (`MediaSessionService`). No telemetry uploaded by app code.
- **Retrofit (`2.12.0`) / OkHttp (`4.10.0`) / Moshi (`1.15.2`)**: Queries public Audius REST API v1 (`api.audius.co`) and sends prompts to Google Generative Language API `v1beta`.
- **Coil (`2.7.0`)**: Fetches remote album/stream artwork into local cache.
- **Room (`2.7.0`) & DataStore (`1.1.7`)**: Stores playlists, favorites, tag overrides, EQ presets, laser preferences, local profile, and optional BYOK Gemini key **strictly on-device**.
- **Firebase SDKs (`firebase-ai`, `firebase-auth`, `firebase-firestore`, `firebase-appcheck-*`)**: Currently **commented out** in `app/build.gradle.kts` (R8 rules staged). Re-review this form immediately once enabled!

### Suggested Play Console Data Safety Answers (`v1.0.0-internal`)
- **Does your app collect or share any of the required user data types?**
  - **Yes** — if a user interacts with **Viernes AI**, the text prompt and audio session context (current track title/artist/genre, EQ curve, output device category) are **transmitted over HTTPS** to Google Gemini API.
  - **Note on local audio files:** Files accessed via `READ_MEDIA_AUDIO` are **played locally on-device** and are **not uploaded** to developer servers.
  - **Note on Audius streaming:** Search queries entered by the user are sent to public Audius API discovery nodes over HTTPS.
- **Data types to declare if applicable:**
  - *Audio / Music files*: Accessed on-device only — **not collected/shared** off-device (confirm ephemeral/local-only processing).
  - *App interactions / In-app search history*: User prompts sent to Gemini AI & search queries sent to Audius — **not linked to verified identity**, **encrypted in transit (HTTPS)**.
  - *User profile (name/email in local `PerfilSheet`)*: Stored **locally only** in DataStore (revisit and declare *Personal info* as soon as Firebase Auth/Firestore are enabled).
- **Is all data encrypted in transit?**
  - **Important check:** `app/src/main/AndroidManifest.xml` currently sets `android:usesCleartextTraffic="true"` (to support arbitrary user-added HTTP radio streams). Before declaring *"All data encrypted in transit"*, restrict cleartext traffic via a `network_security_config.xml` or confirm only HTTPS endpoints are used by default.
- **Do you provide a way for users to request data deletion?**
  - Users can delete their BYOK API key, playlists, and local history inside the app (or clear app data/uninstall). Add a public privacy policy URL before moving past Internal Testing.

---

## 2. Store Listing & Graphic Assets Checklist

- [ ] **App Name:** `MyFlow`
- [ ] **Short description** (≤ 80 chars) & **Full description** (≤ 4,000 chars, ES/EN)
- [ ] **App Icon (512×512 PNG, 32-bit, no alpha):** Export from `app/src/main/res/drawable/myflow_icon.png` (confirm pure `#000000` background and centered artwork).
- [ ] **Adaptive Launcher Icons (verified in APK):**
  - `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` & `ic_launcher_round.xml`
  - `app/src/main/res/drawable/ic_launcher_foreground.xml` & `ic_launcher_background.xml` (`#000000`)
  - Legacy PNGs in `mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}`
- [ ] **Feature Graphic / Banner (1024×500 PNG or JPG, no alpha):** Recommended hero visual showing the Antigravity 3D sculpture on pure OLED black with **MyFlow** wordmark.
- [ ] **Phone Screenshots (minimum 2, recommended 4–6 in 9:16 portrait, e.g., 1080×1920):**
  1. `WelcomeScreen` (animated glassmorphism hero + **INICIAR** button)
  2. `LibraryScreen` (*Álbumes para ti*, *Mis mixes*, *Likes recientes*)
  3. `NowPlayingScreen` with `LaserMeshVisualizer` ("Antigravity 3D" active)
  4. `AudioStudioScreen` (10-band EQ + THX 360° + Auto Pre-Amp)
  5. `AjustesYAcercaSheet` (**Láser** tab & **Acerca** Google Play Original spec card)
- [ ] **Foreground Service Declaration (Android 14+):** Declare `mediaPlayback` use case with a short demo video if requested by Play Console.
- [ ] **Privacy Policy URL:** Required before promoting beyond Internal Testing.

---

## 3. Release Signing, `.aab` Build & Verification Checklist

### Step 1 — Pre-release security checks
- [ ] Verify `local.properties` / `.env` and `my-upload-key.jks` are **not** committed to Git.
- [ ] Before **public** launch (post-Internal Testing), migrate **Viernes AI** from raw BYOK/BuildConfig key to **Firebase AI Logic + App Check** and remove `android:usesCleartextTraffic="true"` (or scope via `network_security_config.xml`).
- [ ] Increment `versionCode` in `app/build.gradle.kts` for every new upload to Play Console.

### Step 2 — Run CI / unit tests locally
```bash
./gradlew :app:testDebugUnitTest --no-daemon
```

### Step 3 — Build signed release App Bundle (`.aab` with R8)
```bash
export KEYSTORE_PATH="$PWD/my-upload-key.jks"
export STORE_PASSWORD="YOUR_STORE_PASSWORD"
export KEY_PASSWORD="YOUR_KEY_PASSWORD"

./gradlew :app:bundleRelease --no-daemon
```
- Verify bundle generated at: `app/build/outputs/bundle/release/app-release.aab`
- Verify R8 mapping generated at: `app/build/outputs/mapping/release/mapping.txt`

### Step 4 — Upload to Google Play Console (Internal Testing)
- [ ] Upload `app-release.aab` to **Testing → Internal testing → Create new release**.
- [ ] Upload `mapping.txt` as the **Deobfuscation file** (enables readable crash stack traces).
- [ ] Verify Play App Signing enrollment on first upload.
- [ ] Add internal tester emails and smoke-test on a physical device:
  - Cold start (`WelcomeScreen` → **INICIAR** → `READ_MEDIA_AUDIO` prompt)
  - Local playback + Media3 notification + background lockscreen controls
  - 10-band EQ / presets / `LaserMeshVisualizer` ("Antigravity 3D")
  - Audius streaming + **Viernes AI** function calling (verifies R8 keep rules for Retrofit/Moshi/`kotlinx.serialization`).

### Step 5 — Optional Perfetto / Macrobenchmark Validation
```bash
./gradlew :benchmark:connectedBenchmarkAndroidTest --no-daemon
```
Open the resulting `.perfetto-trace` files from `benchmark/build/outputs/connected_android_test_additional_output/` in [https://ui.perfetto.dev](https://ui.perfetto.dev) to inspect `coldStartup`, `Choreographer#doFrame`, `RenderThread`, and GC activity.
