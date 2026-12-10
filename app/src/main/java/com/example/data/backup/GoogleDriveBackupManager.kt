package com.example.data.backup

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.UUID
import java.util.concurrent.TimeUnit

data class DriveBackupMetadata(
    val fileId: String,
    val name: String,
    val modifiedTimeIso: String
)

sealed interface DriveUploadResult {
    data class Success(
        val fileId: String,
        val updatedAt: Long,
        val signature: String,
        val alreadyUpToDate: Boolean = false
    ) : DriveUploadResult

    /**
     * Détecté lorsqu'un autre appareil a enregistré une sauvegarde plus récente dans appDataFolder.
     * Évite qu'un ancien appareil n'écrase silencieusement les données récentes de l'utilisateur.
     */
    data class ConflictDetected(
        val remoteSummary: BackupSummary,
        val remoteFileId: String,
        val remoteModifiedTimeIso: String
    ) : DriveUploadResult

    data class NeedsReauth(val message: String) : DriveUploadResult
    data class Error(val message: String, val isOffline: Boolean = false) : DriveUploadResult
}

sealed interface DriveDownloadResult {
    data class Found(
        val fileId: String,
        val modifiedTimeIso: String,
        val summary: BackupSummary
    ) : DriveDownloadResult

    data object NotFound : DriveDownloadResult
    data class NeedsReauth(val message: String) : DriveDownloadResult
    data class Error(val message: String, val isOffline: Boolean = false) : DriveDownloadResult
}

/**
 * Client Google Drive REST v3 strictement cantonné à l'espace caché `appDataFolder`.
 *
 * Garde-fous implémentés :
 * 1. Fichier unique `juwayote_backup.json` dans `appDataFolder` : création initiale via POST,
 *    puis mises à jour en place via PATCH (sans doublons). Si le fichier a été supprimé côté
 *    Google (404), recréation propre automatique.
 * 2. Verrou `Mutex` empêchant toute exécution concurrente entre sauvegarde manuelle,
 *    sauvegarde automatique (debounce) et restauration.
 * 3. Gestion explicite des erreurs HTTP :
 *    - `401` : purge du jeton via `GoogleAuthUtil.clearToken`, renouvellement silencieux, 1 nouvel essai.
 *    - `403` : distinction entre API Drive non activée, scope révoqué et quota dépassé.
 *    - `429` / `5xx` : réessai prudent avec backoff exponentiel (max 2 tentatives, respect de `Retry-After`).
 * 4. Détection de conflit multi-appareils via `updatedAt` + `deviceId` + `contentSignature`.
 */
class GoogleDriveBackupManager(
    context: Context,
    private val authManager: GoogleDriveAuthManager,
    private val jsonBackupManager: JsonBackupManager = JsonBackupManager()
) {

    private val appContext = context.applicationContext
    private val operationMutex = Mutex()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    companion object {
        const val BACKUP_FILE_NAME = "juwayote_backup.json"
        private const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
        private const val DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"
        private const val MAX_RETRY_ATTEMPTS = 2
    }

    /**
     * Sauvegarde les données locales dans `appDataFolder` (création ou PATCH).
     */
    suspend fun uploadBackup(
        knownEmail: String?,
        payload: JuwayoteBackupPayload,
        cachedFileId: String?,
        lastSyncedRemoteUpdatedAt: Long,
        forceOverwriteRemote: Boolean = false
    ): DriveUploadResult = operationMutex.withLock {
        if (!isNetworkAvailable()) {
            return@withLock DriveUploadResult.Error(
                message = "Aucune connexion internet détectée. Tes données restent enregistrées localement.",
                isOffline = true
            )
        }

        val localSignature = jsonBackupManager.computeSignature(payload)

        // 1. Localiser le fichier existant dans appDataFolder pour éviter tout doublon
        val existingMeta = when (val findRes = findBackupMetadataInternal(knownEmail)) {
            is InternalCallResult.Success -> findRes.value
            is InternalCallResult.NeedsReauth -> return@withLock DriveUploadResult.NeedsReauth(findRes.message)
            is InternalCallResult.Failure -> {
                // Si la recherche échoue mais qu'on a déjà un fileId, on peut tenter le PATCH quand même si forceOverwriteRemote
                if (!cachedFileId.isNullOrBlank() && forceOverwriteRemote) {
                    DriveBackupMetadata(cachedFileId, BACKUP_FILE_NAME, "")
                } else {
                    return@withLock DriveUploadResult.Error(findRes.message, findRes.isOffline)
                }
            }
        }

        // 2. Protection contre l'écrasement silencieux d'une sauvegarde plus récente venant d'un autre appareil
        if (existingMeta != null && !forceOverwriteRemote) {
            when (val dlRes = downloadBackupFileInternal(knownEmail, existingMeta.fileId)) {
                is InternalCallResult.Success -> {
                    val remoteSummary = runCatching {
                        jsonBackupManager.parseAndSummarize(dlRes.value)
                    }.getOrNull()

                    if (remoteSummary != null) {
                        if (remoteSummary.contentSignature == localSignature) {
                            return@withLock DriveUploadResult.Success(
                                fileId = existingMeta.fileId,
                                updatedAt = remoteSummary.payload.updatedAt,
                                signature = localSignature,
                                alreadyUpToDate = true
                            )
                        }

                        val remoteFromOtherDevice =
                            remoteSummary.payload.deviceId.isNotBlank() &&
                                payload.deviceId.isNotBlank() &&
                                remoteSummary.payload.deviceId != payload.deviceId

                        val remoteIsNewerOrUnmerged =
                            lastSyncedRemoteUpdatedAt == 0L ||
                                remoteSummary.payload.updatedAt > lastSyncedRemoteUpdatedAt

                        if (remoteFromOtherDevice && remoteIsNewerOrUnmerged) {
                            return@withLock DriveUploadResult.ConflictDetected(
                                remoteSummary = remoteSummary,
                                remoteFileId = existingMeta.fileId,
                                remoteModifiedTimeIso = existingMeta.modifiedTimeIso
                            )
                        }
                    }
                }
                is InternalCallResult.NeedsReauth -> return@withLock DriveUploadResult.NeedsReauth(dlRes.message)
                is InternalCallResult.Failure -> {
                    // Si le fichier a disparu entre-temps (404), on continuera en création POST
                    if (dlRes.httpCode != 404) {
                        return@withLock DriveUploadResult.Error(dlRes.message, dlRes.isOffline)
                    }
                }
            }
        }

        val jsonContent = jsonBackupManager.serialize(payload)

        // 3. Création (POST) ou mise à jour en place (PATCH)
        val targetFileId = existingMeta?.fileId
        val uploadResult = if (targetFileId != null) {
            val patchRes = uploadMultipartInternal(
                knownEmail = knownEmail,
                fileId = targetFileId,
                jsonContent = jsonContent
            )
            // Si le fichier distant a été supprimé (404), on recrée proprement via POST
            if (patchRes is InternalCallResult.Failure && patchRes.httpCode == 404) {
                uploadMultipartInternal(
                    knownEmail = knownEmail,
                    fileId = null,
                    jsonContent = jsonContent
                )
            } else {
                patchRes
            }
        } else {
            uploadMultipartInternal(
                knownEmail = knownEmail,
                fileId = null,
                jsonContent = jsonContent
            )
        }

        when (uploadResult) {
            is InternalCallResult.Success -> DriveUploadResult.Success(
                fileId = uploadResult.value,
                updatedAt = payload.updatedAt,
                signature = localSignature,
                alreadyUpToDate = false
            )
            is InternalCallResult.NeedsReauth -> DriveUploadResult.NeedsReauth(uploadResult.message)
            is InternalCallResult.Failure -> DriveUploadResult.Error(uploadResult.message, uploadResult.isOffline)
        }
    }

    /**
     * Télécharge et valide strictement la sauvegarde présente dans `appDataFolder`.
     */
    suspend fun downloadLatestBackup(knownEmail: String?): DriveDownloadResult = operationMutex.withLock {
        if (!isNetworkAvailable()) {
            return@withLock DriveDownloadResult.Error(
                message = "Aucune connexion internet. Impossible de vérifier Google Drive.",
                isOffline = true
            )
        }

        val meta = when (val findRes = findBackupMetadataInternal(knownEmail)) {
            is InternalCallResult.Success -> findRes.value
            is InternalCallResult.NeedsReauth -> return@withLock DriveDownloadResult.NeedsReauth(findRes.message)
            is InternalCallResult.Failure -> return@withLock DriveDownloadResult.Error(findRes.message, findRes.isOffline)
        } ?: return@withLock DriveDownloadResult.NotFound

        val rawJson = when (val dlRes = downloadBackupFileInternal(knownEmail, meta.fileId)) {
            is InternalCallResult.Success -> dlRes.value
            is InternalCallResult.NeedsReauth -> return@withLock DriveDownloadResult.NeedsReauth(dlRes.message)
            is InternalCallResult.Failure -> {
                return@withLock if (dlRes.httpCode == 404) {
                    DriveDownloadResult.NotFound
                } else {
                    DriveDownloadResult.Error(dlRes.message, dlRes.isOffline)
                }
            }
        }

        val summary = try {
            jsonBackupManager.parseAndSummarize(rawJson)
        } catch (e: Exception) {
            return@withLock DriveDownloadResult.Error(
                "Sauvegarde Google Drive incompatible ou corrompue : ${e.localizedMessage ?: "format invalide"}"
            )
        }

        DriveDownloadResult.Found(
            fileId = meta.fileId,
            modifiedTimeIso = meta.modifiedTimeIso,
            summary = summary
        )
    }

    private suspend fun findBackupMetadataInternal(
        knownEmail: String?
    ): InternalCallResult<DriveBackupMetadata?> {
        val query = URLEncoder.encode("name='$BACKUP_FILE_NAME' and trashed=false", "UTF-8")
        val url = "$DRIVE_FILES_URL?spaces=appDataFolder&q=$query" +
            "&fields=files(id,name,modifiedTime)&orderBy=modifiedTime%20desc&pageSize=5"

        return executeAuthorizedCall(knownEmail = knownEmail, buildRequest = { token ->
            Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
                .get()
                .build()
        }) { body ->
            val root = JSONObject(body)
            val files = root.optJSONArray("files")
            if (files == null || files.length() == 0) {
                null
            } else {
                val first = files.getJSONObject(0)
                DriveBackupMetadata(
                    fileId = first.getString("id"),
                    name = first.optString("name", BACKUP_FILE_NAME),
                    modifiedTimeIso = first.optString("modifiedTime", "")
                )
            }
        }
    }

    private suspend fun downloadBackupFileInternal(
        knownEmail: String?,
        fileId: String
    ): InternalCallResult<String> {
        val url = "$DRIVE_FILES_URL/$fileId?alt=media"
        return executeAuthorizedCall(knownEmail = knownEmail, buildRequest = { token ->
            Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
                .get()
                .build()
        }) { body -> body }
    }

    /**
     * Envoie le JSON en `multipart/related`.
     * IMPORTANT : `parents: ["appDataFolder"]` est obligatoire en `POST` (création)
     * et INTERDIT en `PATCH` (mise à jour) par l'API Google Drive v3.
     */
    private suspend fun uploadMultipartInternal(
        knownEmail: String?,
        fileId: String?,
        jsonContent: String
    ): InternalCallResult<String> {
        val isPatch = !fileId.isNullOrBlank()
        val url = if (isPatch) {
            "$DRIVE_UPLOAD_URL/$fileId?uploadType=multipart&fields=id"
        } else {
            "$DRIVE_UPLOAD_URL?uploadType=multipart&fields=id"
        }

        val metadataJson = JSONObject().apply {
            put("name", BACKUP_FILE_NAME)
            put("mimeType", "application/json")
            if (!isPatch) {
                put("parents", org.json.JSONArray().put("appDataFolder"))
            }
        }.toString()

        val boundary = "juwayote_${UUID.randomUUID().toString().replace("-", "")}"
        val multipartPayload = buildString {
            append("--$boundary\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(metadataJson)
            append("\r\n--$boundary\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(jsonContent)
            append("\r\n--$boundary--\r\n")
        }

        val bodyMediaType = "multipart/related; boundary=$boundary".toMediaType()

        return executeAuthorizedCall(knownEmail = knownEmail, buildRequest = { token ->
            val requestBody = multipartPayload.toRequestBody(bodyMediaType)
            val builder = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
            if (isPatch) {
                builder.patch(requestBody)
            } else {
                builder.post(requestBody)
            }
            builder.build()
        }) { body ->
            JSONObject(body).getString("id")
        }
    }

    /**
     * Exécute un appel HTTP vers Google Drive avec :
     * - Renouvellement silencieux automatique du jeton sur `401 Unauthorized` (1 essai).
     * - Backoff exponentiel prudent sur `429` / `5xx` (max 2 réessais).
     * - Parsing lisible des erreurs `403` (API désactivée, scope manquant, quota).
     */
    private suspend fun <T> executeAuthorizedCall(
        knownEmail: String?,
        buildRequest: (String) -> Request,
        parseSuccess: (String) -> T
    ): InternalCallResult<T> {
        var authAttempt = authManager.getValidAccessToken(knownEmail)
        var usedToken = when (authAttempt) {
            is AuthFlowResult.Authorized -> authAttempt.accessToken
            is AuthFlowResult.ResolutionRequired -> {
                return InternalCallResult.NeedsReauth("Autorisation Google requise. Appuie sur « Se reconnecter ».")
            }
            is AuthFlowResult.Cancelled -> {
                return InternalCallResult.NeedsReauth("Connexion Google requise pour continuer.")
            }
            is AuthFlowResult.Error -> {
                return if (authAttempt.isNeedsReauth) {
                    InternalCallResult.NeedsReauth(authAttempt.message)
                } else {
                    InternalCallResult.Failure(authAttempt.message)
                }
            }
        }

        var didTokenRefresh = false
        var retryAttempt = 0

        while (true) {
            try {
                val responseTuple = withContext(Dispatchers.IO) {
                    httpClient.newCall(buildRequest(usedToken)).execute().use { resp ->
                        Triple(resp.code, resp.header("Retry-After"), resp.body?.string().orEmpty())
                    }
                }
                val code = responseTuple.first
                val retryAfterHeader = responseTuple.second
                val body = responseTuple.third

                if (code in 200..299) {
                    return InternalCallResult.Success(parseSuccess(body))
                }

                // 401 : Jeton expiré (~1h) -> on purge le cache Play Services et on tente 1 renouvellement silencieux
                if (code == 401 && !didTokenRefresh) {
                    didTokenRefresh = true
                    authAttempt = authManager.invalidateAndRefreshSilently(usedToken, knownEmail)
                    when (authAttempt) {
                        is AuthFlowResult.Authorized -> {
                            usedToken = authAttempt.accessToken
                            continue
                        }
                        is AuthFlowResult.ResolutionRequired -> {
                            return InternalCallResult.NeedsReauth(
                                "Session Google expirée. Appuie sur « Se reconnecter » sans risque pour tes données locales."
                            )
                        }
                        is AuthFlowResult.Cancelled -> {
                            return InternalCallResult.NeedsReauth("Session Google expirée.")
                        }
                        is AuthFlowResult.Error -> {
                            return if (authAttempt.isNeedsReauth) {
                                InternalCallResult.NeedsReauth(authAttempt.message)
                            } else {
                                InternalCallResult.Failure(authAttempt.message)
                            }
                        }
                    }
                }

                // 429 (Too Many Requests) ou 5xx (erreur temporaire Google) -> backoff prudent
                if ((code == 429 || code in 500..599) && retryAttempt < MAX_RETRY_ATTEMPTS) {
                    retryAttempt++
                    val retryAfterMs = retryAfterHeader?.toLongOrNull()?.coerceIn(1L, 10L)?.times(1000L)
                    val backoffMs = retryAfterMs ?: (1000L * (1L shl (retryAttempt - 1)))
                    delay(backoffMs)
                    continue
                }

                return mapHttpError(code, body)
            } catch (e: SocketTimeoutException) {
                if (retryAttempt < MAX_RETRY_ATTEMPTS) {
                    retryAttempt++
                    delay(1200L)
                    continue
                }
                return InternalCallResult.Failure(
                    "Délai d'attente dépassé lors de la communication avec Google Drive.",
                    isOffline = true
                )
            } catch (e: UnknownHostException) {
                return InternalCallResult.Failure(
                    "Impossible de joindre Google Drive. Vérifie ta connexion internet.",
                    isOffline = true
                )
            } catch (e: IOException) {
                return InternalCallResult.Failure(
                    "Coupure réseau pendant le transfert Google Drive : ${e.localizedMessage ?: "erreur E/S"}",
                    isOffline = true
                )
            } catch (e: Exception) {
                return InternalCallResult.Failure(
                    "Erreur inattendue Google Drive : ${e.localizedMessage ?: "erreur interne"}"
                )
            }
        }
    }

    private fun <T> mapHttpError(code: Int, body: String): InternalCallResult<T> {
        val reason = runCatching {
            val errObj = JSONObject(body).optJSONObject("error")
            val firstReason = errObj?.optJSONArray("errors")?.optJSONObject(0)?.optString("reason", "")
            firstReason.orEmpty()
        }.getOrDefault("")

        return when (code) {
            401 -> InternalCallResult.NeedsReauth(
                "Jeton Google expiré ou invalide. Reconnecte ton compte pour reprendre la sauvegarde."
            )
            403 -> {
                when (reason) {
                    "insufficientPermissions", "authError" -> InternalCallResult.NeedsReauth(
                        "Permission Google Drive refusée ou révoquée. Reconnecte-toi et accepte l'accès appDataFolder."
                    )
                    "accessNotConfigured" -> InternalCallResult.Failure(
                        "L'API Google Drive n'est pas activée sur le projet Google Cloud Console.",
                        httpCode = 403
                    )
                    "rateLimitExceeded", "userRateLimitExceeded", "quotaExceeded", "storageQuotaExceeded" ->
                        InternalCallResult.Failure(
                            "Quota Google Drive temporairement atteint. Réessaie dans quelques minutes.",
                            httpCode = 403
                        )
                    else -> InternalCallResult.Failure(
                        "Accès Google Drive refusé (403). Vérifie les autorisations OAuth et le quota Drive.",
                        httpCode = 403
                    )
                }
            }
            404 -> InternalCallResult.Failure(
                "Fichier de sauvegarde introuvable dans l'espace caché Google Drive (404).",
                httpCode = 404
            )
            429 -> InternalCallResult.Failure(
                "Trop de requêtes vers Google Drive (429). Patiente quelques instants avant de réessayer.",
                httpCode = 429
            )
            in 500..599 -> InternalCallResult.Failure(
                "Service Google Drive momentanément indisponible ($code). Réessaie plus tard.",
                httpCode = code
            )
            else -> InternalCallResult.Failure(
                "Erreur Google Drive ($code).",
                httpCode = code
            )
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private sealed interface InternalCallResult<out T> {
        data class Success<T>(val value: T) : InternalCallResult<T>
        data class NeedsReauth(val message: String) : InternalCallResult<Nothing>
        data class Failure(
            val message: String,
            val isOffline: Boolean = false,
            val httpCode: Int = 0
        ) : InternalCallResult<Nothing>
    }
}
