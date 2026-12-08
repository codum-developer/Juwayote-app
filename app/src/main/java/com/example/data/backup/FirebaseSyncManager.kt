package com.example.data.backup

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.local.CurrencyCode
import com.example.data.local.ExpenseEntity
import com.example.data.local.PersonEntity
import com.example.data.local.ProductEntity
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

@Keep
@IgnoreExtraProperties
data class FirebaseAccountInfo(
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null
)

/**
 * Gère la connexion Google via Jetpack Credential Manager et la sauvegarde/restauration
 * Cloud sur Cloud Firestore (base configurée dans R.string.firestore_database_id).
 * Aucun mot de passe n'est jamais demandé, stocké ou affiché.
 */
class FirebaseSyncManager(
    context: Context,
    private val jsonBackupManager: JsonBackupManager = JsonBackupManager()
) {
    private val appContext: Context = context.applicationContext

    private val authOrNull: FirebaseAuth?
        get() = runCatching { Firebase.auth }.getOrNull()

    private val dbOrNull: FirebaseFirestore?
        get() = runCatching {
            val activeProjectId = runCatching { FirebaseApp.getInstance().options.projectId }.getOrNull()
            val configuredDbId = appContext.getString(R.string.firestore_database_id).trim()
            val isAiStudioProvisionedProject = activeProjectId == "gen-lang-client-0667058560"
            if (configuredDbId.isBlank() || configuredDbId == "(default)" ||
                (!isAiStudioProvisionedProject && configuredDbId.startsWith("ai-studio-android-"))
            ) {
                FirebaseFirestore.getInstance()
            } else {
                FirebaseFirestore.getInstance(configuredDbId)
            }
        }.getOrNull()

    fun observeAccountState(): Flow<FirebaseAccountInfo?> = callbackFlow {
        val currentAuth = authOrNull
        if (currentAuth == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser?.toAccountInfo())
        }
        currentAuth.addAuthStateListener(listener)
        awaitClose { currentAuth.removeAuthStateListener(listener) }
    }

    fun getCurrentAccount(): FirebaseAccountInfo? = authOrNull?.currentUser?.toAccountInfo()

    private fun requireUserId(): String {
        return authOrNull?.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Connecte d'abord un compte Google pour utiliser le Cloud.")
    }

    /**
     * Connexion silencieuse au démarrage si une session Google autorisée existe déjà.
     */
    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onComplete: (FirebaseAccountInfo?) -> Unit
    ) {
        val currentAuth = authOrNull ?: run {
            onComplete(null)
            return
        }
        val current = currentAuth.currentUser
        if (current != null) {
            onComplete(current.toAccountInfo())
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id).trim()
        } catch (_: Exception) {
            ""
        }
        if (clientId.isBlank()) {
            onComplete(null)
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        scope.launch {
            try {
                val cred = credentialManager.getCredential(context, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val res = currentAuth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onComplete(res.user?.toAccountInfo())
                } else {
                    onComplete(null)
                }
            } catch (_: Exception) {
                onComplete(null)
            }
        }
    }

    /**
     * Connexion interactive Google via Jetpack Credential Manager (GetSignInWithGoogleOption).
     */
    suspend fun signInInteractive(
        activity: Activity,
        credentialManager: CredentialManager
    ): Result<FirebaseAccountInfo> {
        val currentAuth = authOrNull ?: return Result.failure(
            IllegalStateException("Configuration Firebase manquante (google-services.json).")
        )
        val clientId = try {
            activity.getString(R.string.default_web_client_id).trim()
        } catch (_: Exception) {
            ""
        }
        if (clientId.isBlank()) {
            return Result.failure(
                IllegalStateException("Configuration Google Sign-In manquante (google-services.json / default_web_client_id).")
            )
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authResult = currentAuth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                val user = authResult.user
                    ?: return Result.failure(IllegalStateException("Compte Firebase introuvable après connexion."))
                Result.success(user.toAccountInfo())
            } else {
                Result.failure(IllegalStateException("Type d'identifiant Google inattendu."))
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            Result.failure(e)
        }
    }

    suspend fun signOut(credentialManager: CredentialManager) {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                authOrNull?.signOut()
            }
        }
    }

    /**
     * Envoie les données locales vers Cloud Firestore sous /users/{uid}/backups/latest
     * et /users/{uid}/expenses/exp_{id} en respectant strictement firestore.rules.
     */
    suspend fun uploadBackup(payload: JuwayoteBackupPayload): Result<Unit> {
        var currentPath = "users/${authOrNull?.currentUser?.uid ?: "unauthenticated"}/backups/latest"
        return try {
            val db = dbOrNull ?: return Result.failure(
                IllegalStateException("Configuration Firebase manquante (google-services.json).")
            )
            val uid = requireUserId()
            val signature = jsonBackupManager.computeSignature(payload)
            val totalCdf = payload.expenses.filter { it.currency == CurrencyCode.CDF }.sumOf { it.amount }
            val totalUsd = payload.expenses.filter { it.currency == CurrencyCode.USD }.sumOf { it.amount }

            val entitiesMaps = payload.entities.take(500).map { ent ->
                mapOf(
                    "id" to ent.id,
                    "name" to ent.name,
                    "createdAt" to ent.createdAt
                )
            }
            val productsMaps = payload.products.take(500).map { prod ->
                mapOf(
                    "id" to prod.id,
                    "name" to prod.name,
                    "createdAt" to prod.createdAt
                )
            }

            val latestRef = db.collection("users").document(uid).collection("backups").document("latest")
            currentPath = latestRef.path
            val existingSnapshot = latestRef.get().await()

            if (existingSnapshot.exists()) {
                val updateData = mapOf(
                    "signature" to signature,
                    "usdToCdfRate" to payload.usdToCdfRate,
                    "entityCount" to entitiesMaps.size,
                    "productCount" to productsMaps.size,
                    "expenseCount" to payload.expenses.size,
                    "totalCdf" to totalCdf,
                    "totalUsd" to totalUsd,
                    "entities" to entitiesMaps,
                    "products" to productsMaps,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                latestRef.update(updateData).await()
            } else {
                val createData = mapOf(
                    "userId" to uid,
                    "signature" to signature,
                    "usdToCdfRate" to payload.usdToCdfRate,
                    "entityCount" to entitiesMaps.size,
                    "productCount" to productsMaps.size,
                    "expenseCount" to payload.expenses.size,
                    "totalCdf" to totalCdf,
                    "totalUsd" to totalUsd,
                    "entities" to entitiesMaps,
                    "products" to productsMaps,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                latestRef.set(createData).await()
            }

            // Remplacement propre des documents de dépenses dans /users/{uid}/expenses
            val expensesCol = db.collection("users").document(uid).collection("expenses")
            currentPath = expensesCol.path
            val existingExpenses = expensesCol.get().await()
            if (!existingExpenses.isEmpty) {
                existingExpenses.documents.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { doc -> batch.delete(doc.reference) }
                    batch.commit().await()
                }
            }

            val validExpenses = payload.expenses.filter { it.amount > 0.0 && it.timestamp > 0L }
            validExpenses.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { exp ->
                    val docRef = expensesCol.document("exp_${exp.id}")
                    val expPayload = buildMap<String, Any> {
                        put("userId", uid)
                        put("localId", exp.id)
                        put("amount", exp.amount)
                        put("currency", exp.currency.name)
                        put("entityId", exp.entityId)
                        put("productId", exp.productId)
                        put("timestamp", exp.timestamp)
                        if (exp.note.isNotBlank()) {
                            put("note", exp.note.take(500))
                        }
                        put("backupSignature", signature)
                        put("createdAt", FieldValue.serverTimestamp())
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    batch.set(docRef, expPayload)
                }
                batch.commit().await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    /**
     * Télécharge la sauvegarde Cloud la plus récente de l'utilisateur authentifié.
     */
    suspend fun downloadLatestBackupSummary(): Result<BackupSummary?> {
        var currentPath = "users/${authOrNull?.currentUser?.uid ?: "unauthenticated"}/backups/latest"
        return try {
            val db = dbOrNull ?: return Result.failure(
                IllegalStateException("Configuration Firebase manquante (google-services.json).")
            )
            val uid = requireUserId()
            val latestRef = db.collection("users").document(uid).collection("backups").document("latest")
            currentPath = latestRef.path
            val snapshot = latestRef.get().await()
            if (!snapshot.exists()) {
                return Result.success(null)
            }

            val rate = (snapshot.get("usdToCdfRate") as? Number)?.toDouble() ?: 2850.0
            val rawEntities = snapshot.get("entities") as? List<*> ?: emptyList<Any>()
            val entities = rawEntities.mapNotNull { item ->
                val map = item as? Map<*, *> ?: return@mapNotNull null
                PersonEntity(
                    id = (map["id"] as? Number)?.toLong() ?: 0L,
                    name = (map["name"] as? String).orEmpty(),
                    createdAt = (map["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
                )
            }.filter { it.name.isNotBlank() }

            val rawProducts = snapshot.get("products") as? List<*> ?: emptyList<Any>()
            val products = rawProducts.mapNotNull { item ->
                val map = item as? Map<*, *> ?: return@mapNotNull null
                ProductEntity(
                    id = (map["id"] as? Number)?.toLong() ?: 0L,
                    name = (map["name"] as? String).orEmpty(),
                    createdAt = (map["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
                )
            }.filter { it.name.isNotBlank() }

            val expensesCol = db.collection("users").document(uid).collection("expenses")
            currentPath = expensesCol.path
            val expSnapshots = expensesCol.get().await()
            val expenses = expSnapshots.documents.mapNotNull { doc ->
                val data = doc.data ?: return@mapNotNull null
                val currRaw = data["currency"] as? String ?: CurrencyCode.CDF.name
                val currency = CurrencyCode.entries.firstOrNull { it.name == currRaw } ?: CurrencyCode.CDF
                ExpenseEntity(
                    id = (data["localId"] as? Number)?.toLong() ?: 0L,
                    amount = (data["amount"] as? Number)?.toDouble() ?: 0.0,
                    currency = currency,
                    entityId = (data["entityId"] as? Number)?.toLong() ?: 0L,
                    productId = (data["productId"] as? Number)?.toLong() ?: 0L,
                    timestamp = (data["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                    note = (data["note"] as? String).orEmpty()
                )
            }

            val payload = JuwayoteBackupPayload(
                usdToCdfRate = rate,
                entities = entities,
                products = products,
                expenses = expenses
            )
            Result.success(jsonBackupManager.summarizePayload(payload))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, currentPath)
            Result.failure(e)
        }
    }

    private fun FirebaseUser.toAccountInfo(): FirebaseAccountInfo = FirebaseAccountInfo(
        uid = uid,
        displayName = displayName?.takeIf { it.isNotBlank() } ?: "Utilisateur Juwayote",
        email = email?.takeIf { it.isNotBlank() } ?: "Compte Google associé",
        photoUrl = photoUrl?.toString()
    )
}
