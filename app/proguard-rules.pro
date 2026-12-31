# =============================================================================
# MyFlow — ProGuard / R8 Release Rules (Google Play Production Safe)
# =============================================================================

# Preservar líneas y metadatos para de-ofuscar stack traces en Play Console
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes *Annotation*,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# -----------------------------------------------------------------------------
# Kotlinx Serialization (AppRoute, DeviceAcousticProfile, etc.)
# -----------------------------------------------------------------------------
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keep,allowobfuscation,allowshrinking class <1>$* { *; }
-keep class com.example.model.** { *; }

# -----------------------------------------------------------------------------
# Retrofit + Moshi Kotlin Reflection + OkHttp (Audius API v1)
# -----------------------------------------------------------------------------
-keep class com.example.data.streaming.** { *; }
-keepclassmembers class * {
    @com.squareup.moshi.Json <fields>;
}
-keepclassmembers class kotlin.Metadata {
    public <methods>;
}
-keepattributes Exceptions
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# -----------------------------------------------------------------------------
# Room Database & Entities (local library, playlists, tags, EQ presets)
# -----------------------------------------------------------------------------
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class com.example.data.local.** { *; }
-keep @androidx.room.Dao interface com.example.data.local.** { *; }
-keep class com.example.data.local.ProMusicDatabase { *; }

# -----------------------------------------------------------------------------
# Media3 / ExoPlayer & Playback Service (DSP + background audio)
# -----------------------------------------------------------------------------
-keep class com.example.audio.ProMusicPlaybackService { *; }
-keep class androidx.media3.common.** { *; }
-keep class androidx.media3.session.** { *; }
-keep class androidx.media3.exoplayer.** { *; }
-keepclassmembers class * implements androidx.media3.common.audio.AudioProcessor {
    public <init>(...);
    public *;
}

# -----------------------------------------------------------------------------
# Firebase (AI Logic, Auth, Firestore, App Check) & Gemini / Vertex AI SDKs
# -----------------------------------------------------------------------------
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-keep class com.google.ai.client.generativeai.** { *; }
-keep class com.google.genai.** { *; }
-keep class com.example.data.ai.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.ai.client.generativeai.**
-dontwarn com.google.genai.**
-dontwarn com.google.android.gms.**

# -----------------------------------------------------------------------------
# Kotlin Coroutines
# -----------------------------------------------------------------------------
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# -----------------------------------------------------------------------------
# Suppress harmless warnings from unused optional dependencies
# -----------------------------------------------------------------------------
-dontwarn javax.annotation.**
-dontwarn java.lang.invoke.StringConcatFactory
