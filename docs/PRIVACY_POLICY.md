# Política de Privacidad — MyFlow (`com.albertrt.rtmusic`)

**Última actualización:** 31 de diciembre de 2026  
**Desarrollador:** Jose Alberto Rodríguez Tellez (**Alberto RT — Digital Innovation & AI Solutions**)  
**Contacto:** [linkedin.com/in/rt-innovation-studio159](https://www.linkedin.com/in/rt-innovation-studio159)

---

## 1. Resumen

**MyFlow** es un reproductor de música nativo para Android diseñado bajo un principio de **privacidad local primero**. No vendemos datos personales, no mostramos publicidad dirigida y no subimos tu biblioteca de música local a servidores externos.

## 2. Información que maneja la aplicación

### a) Archivos de audio locales (`READ_MEDIA_AUDIO` / `READ_EXTERNAL_STORAGE`)
- MyFlow accede a los archivos de audio almacenados en tu dispositivo únicamente para indexarlos y reproducirlos localmente mediante **AndroidX Media3 / ExoPlayer**.
- Tus canciones, portadas locales y listas de reproducción **nunca se suben** a los servidores del desarrollador.

### b) Preferencias y datos locales (Room y DataStore)
- Se almacenan **únicamente en tu dispositivo**: playlists, favoritos, etiquetas editadas, presets del ecualizador de 10 bandas, ajustes del visualizador láser 3D, perfiles acústicos por dispositivo y el perfil local opcional (`PerfilSheet`).

### c) Streaming de música abierto (Audius API v1)
- Si decides usar la sección de streaming, las consultas de búsqueda se envían por **HTTPS** a los nodos públicos de **Audius** (`api.audius.co`) para recuperar pistas y portadas.

### d) Asistente de IA (**Viernes AI** — Google Gemini API)
- Cuando envías una instrucción a **Viernes AI**, tu mensaje de texto y el contexto mínimo de reproducción (título, artista, género de la pista actual, curva del ecualizador y tipo de salida de audio) se transmiten de forma cifrada (**HTTPS**) a la **Google Gemini API** para generar la respuesta y ejecutar acciones de audio.
- **No** se envían tus archivos de audio ni tu biblioteca completa.
- Si configuras tu propia clave API (*BYOK*), esta se almacena localmente en DataStore y puedes borrarla en cualquier momento desde **`⋮` → Ajustes → Audio → Gemini API Key**.

## 3. Cifrado y seguridad

- MyFlow exige conexiones cifradas **HTTPS** por defecto mediante `network_security_config.xml` (`cleartextTrafficPermitted="false"`).
- El código de producción se compila con **R8** (minificación y reducción de recursos).

## 4. Eliminación de datos

Puedes eliminar todos los datos almacenados localmente en cualquier momento:
- Borrando tu clave API desde **Ajustes → Audio → Gemini API Key → Borrar**.
- Eliminando playlists/favoritos dentro de la app.
- O borrando los datos de la aplicación / desinstalando **MyFlow** desde los ajustes de Android.

## 5. Cambios a esta política

Si en futuras versiones se habilitan servicios en la nube (por ejemplo, Firebase Authentication, Cloud Firestore o Firebase App Check), actualizaremos esta política y el formulario de **Data Safety** en Google Play Console antes de publicar dichos cambios.
