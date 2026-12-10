package com.example.data.backup

import android.accounts.Account
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class DriveAuthAccount(
    val sub: String,
    val email: String,
    val displayName: String,
    val photoUrl: String?
)

sealed interface AuthFlowResult {
    data class Authorized(
        val accessToken: String,
        val account: DriveAuthAccount?
    ) : AuthFlowResult

    data class ResolutionRequired(val intentSender: IntentSender) : AuthFlowResult
    data object Cancelled : AuthFlowResult
    data class Error(val message: String, val isNeedsReauth: Boolean = false) : AuthFlowResult
}

/**
 * Gestionnaire OAuth Google basé sur AuthorizationClient (Google Play Services Identity)
 * avec scope strictement limité à `drive.appdata` et aux informations de profil de base.
 *
 * Points de fiabilité traités :
 * - Cache mémoire du jeton d'accès avec marge préventive (50 min au lieu de 60 min).
 * - Invalidation via `GoogleAuthUtil.clearToken(...)` sur HTTP 401 avant renouvellement silencieux.
 * - Verrou `Mutex` évitant les demandes d'autorisation concurrentes.
 */
class GoogleDriveAuthManager(context: Context) {

    private val appContext = context.applicationContext
    private val authorizationClient = Identity.getAuthorizationClient(appContext)
    private val tokenMutex = Mutex()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cachedAccessToken: String? = null

    @Volatile
    private var tokenExpiresAtMillis: Long = 0L

    companion object {
        const val SCOPE_DRIVE_APPDATA = "https://www.googleapis.com/auth/drive.appdata"
        private val REQUIRED_SCOPES = listOf(
            Scope(SCOPE_DRIVE_APPDATA),
            Scope("openid"),
            Scope("email"),
            Scope("profile")
        )
        private const val PROACTIVE_TOKEN_TTL_MS = 50L * 60L * 1000L
        private const val USERINFO_ENDPOINT = "https://www.googleapis.com/oauth2/v3/userinfo"
    }

    /**
     * Démarre la connexion Google Drive (interactive si une fenêtre de consentement est requise).
     */
    suspend fun beginInteractiveSignIn(knownEmail: String? = null): AuthFlowResult =
        tokenMutex.withLock {
            authorizeInternal(
                knownEmail = knownEmail,
                allowInteractivePrompt = true,
                fetchUserProfile = true
            )
        }

    /**
     * Traite le retour de l'IntentSender lancé via ActivityResultContracts.StartIntentSenderForResult.
     */
    suspend fun handleInteractiveResult(resultCode: Int, data: Intent?): AuthFlowResult =
        tokenMutex.withLock {
            if (resultCode != Activity.RESULT_OK && data == null) {
                return@withLock AuthFlowResult.Cancelled
            }
            try {
                val authResult = withContext(Dispatchers.Main) {
                    authorizationClient.getAuthorizationResultFromIntent(data)
                }
                processAuthorizationResult(
                    result = authResult,
                    allowInteractivePrompt = false,
                    fetchUserProfile = true
                )
            } catch (e: ApiException) {
                when (e.statusCode) {
                    CommonStatusCodes.CANCELED -> AuthFlowResult.Cancelled
                    CommonStatusCodes.NETWORK_ERROR ->
                        AuthFlowResult.Error("Erreur réseau Google pendant l'authentification.")
                    CommonStatusCodes.DEVELOPER_ERROR ->
                        AuthFlowResult.Error(
                            "Configuration OAuth Android incorrecte (vérifie le SHA-1 et le nom de package dans Google Cloud Console)."
                        )
                    else -> AuthFlowResult.Error(
                        "Échec de l'autorisation Google (${e.statusCode}) : ${e.localizedMessage ?: "erreur inconnue"}"
                    )
                }
            } catch (e: Exception) {
                AuthFlowResult.Error("Erreur inattendue lors de la connexion Google : ${e.localizedMessage}")
            }
        }

    /**
     * Retourne un jeton d'accès valide (en cache ou renouvelé silencieusement si proche de l'expiration).
     */
    suspend fun getValidAccessToken(knownEmail: String?): AuthFlowResult = tokenMutex.withLock {
        val current = cachedAccessToken
        if (!current.isNullOrBlank() && System.currentTimeMillis() < tokenExpiresAtMillis) {
            return@withLock AuthFlowResult.Authorized(current, account = null)
        }
        authorizeInternal(
            knownEmail = knownEmail,
            allowInteractivePrompt = false,
            fetchUserProfile = false
        )
    }

    /**
     * Appelé lorsqu'une requête Drive renvoie 401 Unauthorized :
     * purge le jeton expiré du cache Google Play Services puis tente un renouvellement silencieux.
     */
    suspend fun invalidateAndRefreshSilently(
        expiredToken: String?,
        knownEmail: String?
    ): AuthFlowResult = tokenMutex.withLock {
        cachedAccessToken = null
        tokenExpiresAtMillis = 0L

        if (!expiredToken.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching { GoogleAuthUtil.clearToken(appContext, expiredToken) }
            }
        }

        authorizeInternal(
            knownEmail = knownEmail,
            allowInteractivePrompt = false,
            fetchUserProfile = false
        )
    }

    /**
     * Efface le cache local du jeton lors de la déconnexion sans supprimer les données Room locales.
     */
    suspend fun clearSessionCache() = tokenMutex.withLock {
        val tokenToClear = cachedAccessToken
        cachedAccessToken = null
        tokenExpiresAtMillis = 0L
        if (!tokenToClear.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching { GoogleAuthUtil.clearToken(appContext, tokenToClear) }
            }
        }
    }

    private suspend fun authorizeInternal(
        knownEmail: String?,
        allowInteractivePrompt: Boolean,
        fetchUserProfile: Boolean
    ): AuthFlowResult {
        return try {
            val builder = AuthorizationRequest.Builder()
                .setRequestedScopes(REQUIRED_SCOPES)
            if (!knownEmail.isNullOrBlank()) {
                builder.setAccount(Account(knownEmail, "com.google"))
            }
            val result = withContext(Dispatchers.Main) {
                authorizationClient.authorize(builder.build()).awaitResult()
            }
            processAuthorizationResult(
                result = result,
                allowInteractivePrompt = allowInteractivePrompt,
                fetchUserProfile = fetchUserProfile
            )
        } catch (e: ApiException) {
            when (e.statusCode) {
                CommonStatusCodes.CANCELED -> AuthFlowResult.Cancelled
                CommonStatusCodes.SIGN_IN_REQUIRED,
                CommonStatusCodes.RESOLUTION_REQUIRED -> AuthFlowResult.Error(
                    message = "Session Google expirée ou consentement requis. Reconnecte ton compte.",
                    isNeedsReauth = true
                )
                CommonStatusCodes.NETWORK_ERROR -> AuthFlowResult.Error(
                    message = "Connexion réseau indisponible pour contacter les services Google."
                )
                CommonStatusCodes.DEVELOPER_ERROR -> AuthFlowResult.Error(
                    message = "Configuration OAuth Android invalide (SHA-1 ou client OAuth manquant dans Google Cloud)."
                )
                else -> AuthFlowResult.Error(
                    message = "Erreur Google Auth (${e.statusCode}) : ${e.localizedMessage ?: "erreur inconnue"}"
                )
            }
        } catch (e: Exception) {
            AuthFlowResult.Error("Impossible d'obtenir l'autorisation Google : ${e.localizedMessage}")
        }
    }

    private suspend fun processAuthorizationResult(
        result: AuthorizationResult,
        allowInteractivePrompt: Boolean,
        fetchUserProfile: Boolean
    ): AuthFlowResult {
        if (result.hasResolution()) {
            val pendingIntent = result.pendingIntent
            return if (allowInteractivePrompt && pendingIntent != null) {
                AuthFlowResult.ResolutionRequired(pendingIntent.intentSender)
            } else {
                AuthFlowResult.Error(
                    message = "Ton autorisation Google Drive a expiré ou été révoquée. Appuie sur « Se reconnecter ».",
                    isNeedsReauth = true
                )
            }
        }

        val token = result.accessToken
        if (token.isNullOrBlank()) {
            return AuthFlowResult.Error(
                message = "Aucun jeton d'accès reçu de Google. Réessaie de te connecter.",
                isNeedsReauth = true
            )
        }

        val granted = result.grantedScopes
        if (granted.isNotEmpty() && !granted.contains(SCOPE_DRIVE_APPDATA)) {
            return AuthFlowResult.Error(
                message = "L'accès au dossier caché Google Drive (drive.appdata) n'a pas été accordé.",
                isNeedsReauth = true
            )
        }

        cachedAccessToken = token
        tokenExpiresAtMillis = System.currentTimeMillis() + PROACTIVE_TOKEN_TTL_MS

        val accountInfo = if (fetchUserProfile) {
            fetchGoogleUserInfo(token) ?: result.toGoogleSignInAccount()?.let { gsa ->
                val email = gsa.email.orEmpty()
                if (email.isNotBlank()) {
                    DriveAuthAccount(
                        sub = gsa.id ?: email,
                        email = email,
                        displayName = gsa.displayName ?: email.substringBefore("@"),
                        photoUrl = gsa.photoUrl?.toString()
                    )
                } else null
            }
        } else {
            null
        }

        return AuthFlowResult.Authorized(accessToken = token, account = accountInfo)
    }

    private suspend fun fetchGoogleUserInfo(accessToken: String): DriveAuthAccount? =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url(USERINFO_ENDPOINT)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            try {
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext null
                    val body = resp.body?.string() ?: return@withContext null
                    val json = JSONObject(body)
                    val email = json.optString("email", "")
                    if (email.isBlank()) return@withContext null
                    DriveAuthAccount(
                        sub = json.optString("sub", email),
                        email = email,
                        displayName = json.optString("name", email.substringBefore("@")),
                        photoUrl = json.optString("picture", "").takeIf { it.isNotBlank() }
                    )
                }
            } catch (_: IOException) {
                null
            }
        }
}

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { result ->
        if (cont.isActive) cont.resume(result)
    }
    addOnFailureListener { exception ->
        if (cont.isActive) cont.resumeWithException(exception)
    }
}
