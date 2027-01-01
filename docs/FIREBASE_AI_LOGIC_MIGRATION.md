# Migración de Viernes AI a Firebase AI Logic + App Check

> **Por qué no está activado automáticamente todavía:** En este repositorio aún no existe `app/google-services.json` ni `.firebaserc`. Si se descomentan `firebase-ai` y `firebase-appcheck-*` sin un proyecto Firebase vinculado y sin `init ailogic`, la app lanzará `IllegalStateException` / `PERMISSION_DENIED` al iniciar.

---

## 1. Provisionar Firebase y AI Logic (CLI)

1. Crea o selecciona un proyecto en [Firebase Console](https://console.firebase.google.com).
2. Registra una **app Android** con el paquete final: **`com.albertrt.rtmusic`**.
3. Descarga `google-services.json` y colócalo en `app/google-services.json` *(no lo subas a repositorios públicos si no lo deseas)*.
4. Habilita el servicio backend de **Firebase AI Logic** (obligatorio para evitar `PERMISSION_DENIED`):
   ```bash
   npx -y firebase-tools@latest login
   npx -y firebase-tools@latest init ailogic
   ```
5. En **Firebase Console → App Check**:
   - Registra tu app Android (`com.albertrt.rtmusic`) con **Play Integrity** (producción / Google Play).
   - Agrega un **Debug Token** para pruebas locales y CI.

---

## 2. Descomentar dependencias en `app/build.gradle.kts`

Las versiones ya están declaradas en `gradle/libs.versions.toml` (`firebaseBom = "35.1.0"`). Solo descomenta en `app/build.gradle.kts`:

```kotlin
dependencies {
  implementation(platform(libs.firebase.bom))
  implementation(libs.firebase.ai)
  implementation("com.google.firebase:firebase-appcheck-playintegrity")
  debugImplementation(libs.firebase.appcheck.debug)
}
```
*(Las reglas `keep` de R8 para `com.google.firebase.**` ya están listas en `app/proguard-rules.pro`.)*

---

## 3. Inicializar App Check en una clase `Application`

Crea `app/src/main/java/com/example/MyFlowApp.kt` y declárala en `AndroidManifest.xml` (`android:name=".MyFlowApp"`):

```kotlin
package com.example

import android.app.Application
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.initialize

class MyFlowApp : Application() {
  override fun onCreate() {
    super.onCreate()
    Firebase.initialize(this)
    Firebase.appCheck.installAppCheckProviderFactory(
      if (BuildConfig.DEBUG) {
        DebugAppCheckProviderFactory.getInstance()
      } else {
        PlayIntegrityAppCheckProviderFactory.getInstance()
      }
    )
  }
}
```

> **Tip Debug:** Al correr en modo debug, revisa Logcat buscando `AppCheck debug token:` y registra ese UUID en **Firebase Console → Security → App Check → Manage debug tokens**.

---

## 4. Llamar a Gemini desde `Viernes AI` sin API Key cruda

Reemplaza la llamada REST con clave en `GeminiAudioAgentService`:

```kotlin
import com.google.firebase.Firebase
import com.google.firebase.ai.ai

val model = Firebase.ai.generativeModel(
  modelName = "<modelo_vigente_de_firebase_ai_logic>"
)
val response = model.generateContent(prompt)
val text = response.text
```

> **Nota de modelos:** Verifica siempre el nombre vigente en [Firebase AI Logic Models](https://firebase.google.com/docs/ai-logic/models.md.txt) o usa **Firebase Remote Config** para cambiar el modelo sin recompilar la app.

---

## 5. Limpieza final antes de producción pública

- [ ] Elimina el envío de `GEMINI_API_KEY` en `local.properties` / `BuildConfig`.
- [ ] Actualiza `docs/PRIVACY_POLICY.md` y el formulario de **Data Safety** en Google Play Console si también activas Firebase Auth o Firestore.
- [ ] Prueba `release` / `benchmark` con R8 activado verificando que App Check y Viernes AI respondan sin crashes.
