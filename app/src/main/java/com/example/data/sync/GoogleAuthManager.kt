package com.example.data.sync

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.BuildConfig
import com.example.R
import com.example.model.UserProfile
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Gestor opcional (Local-First) de inicio de sesión con Google usando Credential Manager API
 * (`androidx.credentials.CredentialManager` + `GetGoogleIdOption`) vinculado a Firebase Auth.
 *
 * - Nunca bloquea el arranque ni la reproducción si no existe `google-services.json` o conexión.
 * - Nunca hardcodea el Web Client ID; lo resuelve desde `local.properties` (`BuildConfig.GOOGLE_WEB_CLIENT_ID`),
 *   el recurso generado por `google-services.json` (`R.string.default_web_client_id`) o `strings.xml`.
 */
class GoogleAuthManager(
  private val appContext: Context,
) {

  fun isFirebaseInitialized(): Boolean {
    return runCatching { FirebaseApp.getApps(appContext).isNotEmpty() }.getOrDefault(false)
  }

  /**
   * Resuelve el OAuth 2.0 Web Client ID sin secretos hardcodeados en el código fuente.
   */
  fun resolveWebClientId(context: Context = appContext): String? {
    val fromBuildConfig = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
    if (fromBuildConfig.isNotEmpty() && !fromBuildConfig.startsWith("REPLACE_")) {
      return fromBuildConfig
    }
    // Recurso autogenerado por el plugin google-services cuando app/google-services.json está presente
    val generatedId =
      runCatching {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (resId != 0) context.getString(resId).trim() else ""
      }.getOrDefault("")
    if (generatedId.isNotEmpty() && !generatedId.startsWith("REPLACE_")) {
      return generatedId
    }
    val overrideId =
      runCatching { context.getString(R.string.google_web_client_id_override).trim() }
        .getOrDefault("")
    return overrideId.takeIf { it.isNotEmpty() && !it.startsWith("REPLACE_") }
  }

  fun currentSignedInProfile(): UserProfile? {
    if (!isFirebaseInitialized()) return null
    val user = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull() ?: return null
    return UserProfile(
      isSignedIn = true,
      uid = user.uid,
      userName = user.displayName.orEmpty().ifBlank { user.email?.substringBefore("@").orEmpty() },
      userEmail = user.email.orEmpty(),
      photoUrl = user.photoUrl?.toString(),
      provider = "google",
    )
  }

  /**
   * Inicia sesión con Google desde el contexto de la Activity usando Credential Manager + Firebase Auth.
   */
  suspend fun signInWithGoogle(activityContext: Context): Result<UserProfile> {
    if (!isFirebaseInitialized()) {
      return Result.failure(
        IllegalStateException(
          "Falta app/google-services.json de Firebase Console para activar el inicio de sesión con Google."
        )
      )
    }

    val webClientId = resolveWebClientId(activityContext)
    if (webClientId.isNullOrBlank()) {
      return Result.failure(
        IllegalStateException(
          "Configura GOOGLE_WEB_CLIENT_ID en local.properties o agrega app/google-services.json."
        )
      )
    }

    return runCatching {
      val googleIdOption =
        GetGoogleIdOption.Builder()
          .setFilterByAuthorizedAccounts(false)
          .setServerClientId(webClientId)
          .setAutoSelectEnabled(false)
          .build()

      val request =
        GetCredentialRequest.Builder()
          .addCredentialOption(googleIdOption)
          .build()

      val credentialManager = CredentialManager.create(activityContext)
      val response = credentialManager.getCredential(context = activityContext, request = request)
      val credential = response.credential

      if (
        credential !is CustomCredential ||
          credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
      ) {
        throw IllegalStateException("Credencial recibida no compatible con Google Sign-In.")
      }

      val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
      val firebaseCredential =
        GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
      val authResult = FirebaseAuth.getInstance().signInWithCredential(firebaseCredential).awaitNonBlocking()
      val user =
        authResult.user
          ?: throw IllegalStateException("Firebase Auth no devolvió un usuario autenticado.")

      UserProfile(
        isSignedIn = true,
        uid = user.uid,
        userName =
          user.displayName
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: googleIdTokenCredential.displayName
            ?: user.email?.substringBefore("@")
            ?: "Usuario MyFlow",
        userEmail = user.email.orEmpty(),
        photoUrl = user.photoUrl?.toString() ?: googleIdTokenCredential.profilePictureUri?.toString(),
        provider = "google",
      )
    }.recoverCatching { err ->
      when (err) {
        is GetCredentialCancellationException ->
          throw IllegalStateException("Inicio de sesión con Google cancelado.", err)
        is NoCredentialException ->
          throw IllegalStateException(
            "No se encontró una cuenta de Google disponible en el dispositivo.",
            err,
          )
        else -> throw err
      }
    }
  }

  suspend fun signOut(context: Context = appContext) {
    if (isFirebaseInitialized()) {
      runCatching { FirebaseAuth.getInstance().signOut() }
    }
    runCatching {
      CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
    }
  }
}

internal suspend fun <T> Task<T>.awaitNonBlocking(): T =
  suspendCancellableCoroutine { cont ->
    addOnCompleteListener { task ->
      if (!cont.isActive) return@addOnCompleteListener
      val exception = task.exception
      when {
        exception != null -> cont.resumeWithException(exception)
        task.isCanceled -> cont.cancel()
        else -> @Suppress("UNCHECKED_CAST") cont.resume(task.result as T)
      }
    }
  }
