# MyFlow — Reproductor Hi-Fi & Agente Acústico con Gemini 4

![Kotlin](https://img.shields.io/badge/Kotlin-2.0%2B-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Media3](https://img.shields.io/badge/AndroidX-Media3%20%2F%20ExoPlayer-3DDC84?style=flat-square&logo=android&logoColor=white)
![Gemini](https://img.shields.io/badge/AI-Gemini%204%20Hydrogen-ECA8BA?style=flat-square&logo=googlegemini&logoColor=black)
![Audius](https://img.shields.io/badge/Streaming-Audius%20API%20320kbps-CC0FE0?style=flat-square)
![API](https://img.shields.io/badge/Android-API%2026%2B-0D0E12?style=flat-square)

**MyFlow** es un reproductor de audio nativo para Android que combina **ingeniería DSP en tiempo real sin asignaciones de memoria (Zero-GC)**, reproducción híbrida (**biblioteca local + streaming abierto vía Audius**) y control agéntico mediante **Viernes AI**, impulsado por **`gemini-4-hydrogen`** con *Function Calling*.

Diseñado bajo el lenguaje visual **Obsidian Monolith** (`#000000`, `#0D0E12`, `#13161C` y micro-acentos en rosa cuarzo `#ECA8BA`), el sistema prioriza el rendimiento acústico de baja latencia y una interfaz libre de ruido visual.

---

## Características Principales

### 1. Motor DSP en Tiempo Real (Zero-GC)
Pipeline personalizado sobre **Media3 / ExoPlayer** (`ImmersiveDspAudioProcessor`) diseñado para operar en el hilo de audio sin provocar pausas del *Garbage Collector*:
* **Ecualizador Paramétrico de 10 Bandas:** Control independiente de **-12.0 dB a +12.0 dB** (31 Hz, 62 Hz, 125 Hz, 250 Hz, 500 Hz, 1 kHz, 2 kHz, 4 kHz, 8 kHz y 16 kHz).
* **Espacialización THX 360° y Sub-Bass / Epicenter:** Expansión de escena sonora y refuerzo armónico de subgraves procesados en tiempo real.
* **Limitador Soft-Knee + Auto Pre-Amp:** Compresión suave a partir de `-1.0 dBFS` con techo de protección en `-0.3 dBFS` y compensación dinámica de *headroom* para eliminar distorsión (*clipping*) incluso con ganancias altas en graves.

### 2. Reproducción Híbrida Dual (Local + Streaming)
* **Biblioteca Local:** Indexación nativa vía `MediaStore` / `Room` compatible con FLAC, WAV, MP3 y AAC.
* **Streaming Abierto con Audius API:** Búsqueda en vivo y tendencias hasta **320 kbps** sin muros de pago ni DRM, enrutando el flujo HTTP directamente a través de ExoPlayer y el motor DSP de 10 bandas.

### 3. Viernes AI (`gemini-4-hydrogen` + Function Calling)
Asistente acústico y DJ conversacional accesible desde una píldora flotante compacta con entrada de texto y dictado por voz. Configurado con `thinkingLevel = LOW` para respuestas de baja latencia, ejecuta acciones reales sobre el estado de la app:
* `set_equalizer_10_bands`: Traduce solicitudes en lenguaje natural (*"dale pegada tipo Epicenter sin opacar voces"*) a curvas exactas de 10 bandas, Pre-Amp, THX 360° y Sub-Bass.
* `search_and_play_audius`: Interpreta estados de ánimo o géneros, consulta la API de Audius y reproduce al instante con el DSP activo.
* `build_hybrid_session`: Combina pistas locales con resultados en streaming dentro de una misma cola dinámica.

### 4. Inteligencia de Hardware (`AudioDeviceCallback`)
* Detecta automáticamente la salida de audio activa (**Altavoz**, **Auriculares cableados / Aux**, **Bluetooth** o **DAC USB-C**).
* Carga y persiste el perfil acústico específico de cada dispositivo conectado.
* Envía telemetría contextual en vivo a **Viernes AI** (salida activa, fuente de audio, curva actual y estado del limitador) para calibraciones adaptadas al hardware en uso.

---

## Arquitectura del Sistema

```mermaid
flowchart TD
    A[Biblioteca Local\nMediaStore / Room] --> C[Media3 / ExoPlayer]
    B[Audius REST API\nStream 320 kbps] --> C
    C --> D[ImmersiveDspAudioProcessor\nZero-GC Pipeline]
    D --> D1[Auto Pre-Amp]
    D1 --> D2[EQ Paramétrico 10 Bandas]
    D2 --> D3[THX 360° + Epicenter Sub-Bass]
    D3 --> D4[Soft-Knee Peak Limiter -0.3 dBFS]
    D4 --> E[AudioTrack / Hardware Output]

    F[AudioOutputProfileManager\nAudioDeviceCallback] -->|Perfil por Dispositivo| D
    F -->|Telemetría de Hardware| G[Viernes AI\ngemini-4-hydrogen]
    G -->|Function Calling: EQ / Streaming / Cola| C
    G -->|Function Calling: 10 Bandas / DSP| D
```

---

## Especificaciones Técnicas del Pipeline DSP

| Módulo | Rango / Parámetro | Implementación |
| :--- | :--- | :--- |
| **Ecualizador 10 Bandas** | `31 Hz – 16 kHz` (`±12.0 dB`) | Filtros Biquad en punto flotante preasignados |
| **Pre-Amp** | `-12.0 dB` a `+6.0 dB` + Modo Auto | Compensación dinámica de *headroom* |
| **Limitador Soft-Knee** | Umbral `-1.0 dBFS` / Techo `-0.3 dBFS` | Ataque `~1.5 ms`, liberación `~60 ms` (Zero-GC) |
| **Telemetría UI** | Muestreo cada `85 ms` (`@Volatile`) | Activa únicamente cuando `isPlaying == true` |

---

## Stack Tecnológico

* **Lenguaje & UI:** Kotlin, Jetpack Compose, Material 3 (Diseño *Obsidian Monolith*).
* **Audio & Multimedia:** AndroidX Media3 (ExoPlayer, `MediaSessionService`), `AudioProcessor` personalizado, `AudioManager.AudioDeviceCallback`.
* **Inteligencia Artificial:** Google Generative Language API (`gemini-4-hydrogen`, *Function Calling* estructurado).
* **Red & Persistencia:** Retrofit / Ktor (Audius REST API v1), Jetpack DataStore, Room.

---

## Configuración e Instalación

### 1. Clonar el repositorio
```bash
git clone [https://github.com/TU_USUARIO/myflow-android.git](https://github.com/TU_USUARIO/myflow-android.git)
cd myflow-android
```

### 2. Configurar la API Key de Gemini (Seguridad BYOK)
MyFlow admite dos métodos para proveer la clave de **Viernes AI** sin exponer credenciales en el control de versiones:

1. **En compilación local (`local.properties`):**
   Agrega tu clave en el archivo `local.properties` en la raíz del proyecto (ignorado por `.gitignore`):
   ```properties
   GEMINI_API_KEY=tu_api_key_de_google_ai_studio
   ```
2. **En tiempo de ejecución desde la app (Recomendado para APKs compartidos):**
   Compila sin incluir claves en `local.properties` e ingrésala directamente dentro de la app en:
   **Menú (`⋮`) → Ajustes → Gemini API Key (Viernes AI)**. La clave guardada en DataStore tiene prioridad sobre `BuildConfig`.

### 3. Compilar y ejecutar
Abre el proyecto en **Android Studio** (SDK 34+, Min SDK 26) o compila vía Gradle:
```bash
./gradlew assembleDebug
```

---

## Roadmap

- [x] Pipeline DSP Zero-GC de 10 bandas, THX 360° y Epicenter sobre Media3.
- [x] Integración de streaming abierto 320 kbps con Audius API directo al motor DSP.
- [x] Agente conversacional Viernes AI con `gemini-4-hydrogen` y *Function Calling*.
- [x] Limitador Soft-Knee + Auto Pre-Amp + Perfiles automáticos por dispositivo (`AudioDeviceCallback`).
- [ ] Analizador de espectro FFT Radix-2 (60 FPS, Zero-GC) + Auto-EQ basado en energía espectral en vivo.
- [ ] Migración de autenticación IA a Firebase AI Logic + App Check para distribución pública.

---

## Autor

**Alberto RT (Jose Alberto Rodríguez Tellez)**  
Fundador de **Digital Innovation & AI Solutions**  
LinkedIn: [linkedin.com/in/rt-innovation-studio159](https://www.linkedin.com/in/rt-innovation-studio159)
