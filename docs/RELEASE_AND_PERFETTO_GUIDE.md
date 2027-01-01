# Guía Paso a Paso: `.aab` Firmado y Perfilado Perfetto / Macrobenchmark

---

## Parte A — Generar tu `.aab` firmado para Google Play Internal Testing

### 1. Crear tu keystore de subida (solo la primera vez)
Si todavía no tienes `my-upload-key.jks`, créalo en la raíz del proyecto *(está ignorado en `.gitignore` — **nunca** lo subas a GitHub y guarda una copia segura)*:

```bash
keytool -genkeypair -v \
  -keystore my-upload-key.jks \
  -alias upload \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

### 2. Exportar credenciales y compilar el App Bundle con R8
```bash
export KEYSTORE_PATH="$PWD/my-upload-key.jks"
export STORE_PASSWORD="TU_PASSWORD_DE_KEYSTORE"
export KEY_PASSWORD="TU_PASSWORD_DE_LLAVE"

./gradlew :app:bundleRelease --no-daemon
```

### 3. Archivos que debes subir a Google Play Console
1. **App Bundle (`.aab`):**  
   `app/build/outputs/bundle/release/app-release.aab`
2. **Archivo de desofuscación R8 (obligatorio para crashes legibles):**  
   `app/build/outputs/mapping/release/mapping.txt`

Ruta en Play Console:  
**Testing → Internal testing → Create new release → Upload bundle (`app-release.aab`) → App bundle explorer → Upload mapping file (`mapping.txt`)**.

---

## Parte B — Correr Macrobenchmark y Perfetto en tu teléfono físico

### 1. Requisitos del teléfono
- Android físico (recomendado API 29+) conectado por USB.
- **Depuración USB** activada y pantalla desbloqueada.
- Idealmente ≥ 50% de batería y sin modo ahorro de energía.

Verifica conexión:
```bash
adb devices
```

### 2. Ejecutar el Macrobenchmark (build `benchmark` con R8 + `profileable`)
```bash
./gradlew :benchmark:connectedBenchmarkAndroidTest --no-daemon
```

Esto ejecutará `MyFlowMacrobenchmark`:
- **`coldStartup`**: tiempo de arranque en frío hasta el primer cuadro de `WelcomeScreen`.
- **`playerAndLaserFrameTiming`**: latencia de cuadros (`P50 / P90 / P95 / P99`) y *jank* al tocar **INICIAR**, abrir **Player** y renderizar `LaserMeshVisualizer` ("Antigravity 3D").

### 3. Abrir y analizar la traza en Perfetto
1. Encuentra los archivos `.perfetto-trace` generados en:
   ```
   benchmark/build/outputs/connected_android_test_additional_output/benchmark/connected/<tu_dispositivo>/
   ```
2. Abre **[https://ui.perfetto.dev](https://ui.perfetto.dev)** en Chrome o Edge.
3. Arrastra el archivo `.perfetto-trace`.
4. Busca el proceso **`com.albertrt.rtmusic`** y revisa:
   - **`Choreographer#doFrame`** y **`DrawFrame`**: que estén por debajo de `16.6 ms` (60 FPS) o `8.3 ms` (120 FPS).
   - **`RenderThread`**: picos de GPU en `BlendMode.Plus` o sombras.
   - **GC / Heap**: confirmar cero recolecciones frecuentes durante `LaserMeshVisualizer` (arquitectura Zero-GC).
