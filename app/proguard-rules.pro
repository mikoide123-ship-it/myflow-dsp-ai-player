# Preserve readable line numbers and source names for crash stack traces
-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# App models, Room entities/DAOs, Moshi/JSON DTOs, Firestore & AI/streaming data layers
-keep class com.example.model.** { *; }
-keep class com.example.data.local.** { *; }
-keep class com.example.data.sync.** { *; }
-keep class com.example.data.streaming.** { *; }
-keep class com.example.data.ai.** { *; }

# Kotlinx Serialization
-keepattributes *Annotation*
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep,includedescriptorclasses class com.example.**$$serializer { *; }
-keepclassmembers class com.example.** {
  *** Companion;
}
-keepclasseswithmembers class com.example.** {
  kotlinx.serialization.KSerializer serializer(...);
}

# Moshi / Retrofit / OkHttp
-keep class com.squareup.moshi.** { *; }
-dontwarn com.squareup.moshi.**
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keepclassmembers class * {
  @com.squareup.moshi.Json <fields>;
  @retrofit2.http.* <methods>;
}
-dontwarn retrofit2.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Firebase / Auth / Firestore / Credential Manager
-keep class com.google.firebase.** { *; }
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**
