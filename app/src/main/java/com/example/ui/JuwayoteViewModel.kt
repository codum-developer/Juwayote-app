package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.backup.AuthFlowResult
import com.example.data.backup.BackupSummary
import com.example.data.backup.DriveAuthAccount
import com.example.data.backup.DriveDownloadResult
import com.example.data.backup.DriveUploadResult
import com.example.data.backup.GoogleDriveAuthManager
import com.example.data.backup.GoogleDriveBackupManager
import com.example.data.backup.JsonBackupManager
import com.example.data.backup.JuwayoteAnalytics
import com.example.data.backup.RestoreMode
import com.example.data.local.CurrencyCode
import com.example.data.local.ExpenseWithDetails
import com.example.data.local.JuwayoteDatabase
import com.example.data.local.PersonEntity
import com.example.data.local.ProductEntity
import com.example.data.local.RankingRow
import com.example.data.preferences.SecurityPinManager
import com.example.data.preferences.SettingsDataStore
import com.example.data.preferences.UserSettings
import com.example.data.repository.JuwayoteRepository
import com.example.data.repository.PeriodReportData
import com.example.pdf.MonthlyPdfGenerator
import com.example.workers.NotificationScheduler
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar

enum class AppDestination(val label: String) {
    HOME("Sorties"),
    HISTORY("Historique"),
    REPORTS("Rapports"),
    SETTINGS("Paramètres"),
    ABOUT("À propos")
}

enum class DeleteTargetType { EXPENSE, ENTITY, PRODUCT }

data class PendingDeleteTarget(
    val type: DeleteTargetType,
    val id: Long,
    val label: String,
    val linkedExpensesCount: Int = 0
)

data class PendingDriveBackupPreview(
    val fileId: String,
    val modifiedTimeIso: String,
    val summary: BackupSummary
)

enum class RankingCategory {
    ENTITY,
    PRODUCT
}

data class RankingDetailState(
    val category: RankingCategory,
    val rank: Int,
    val row: RankingRow,
    val periodLabel: String,
    val operations: List<ExpenseWithDetails> = emptyList(),
    val isLoading: Boolean = false
)

data class JuwayoteUiState(
    val isReady: Boolean = false,
    val settings: UserSettings = UserSettings(),
    val isPinConfigured: Boolean = false,
    val isHistoryUnlocked: Boolean = false,
    val currentTab: AppDestination = AppDestination.HOME,
    val entities: List<PersonEntity> = emptyList(),
    val products: List<ProductEntity> = emptyList(),
    val expenses: List<ExpenseWithDetails> = emptyList(),
    val reportData: PeriodReportData? = null,
    val rankingDetail: RankingDetailState? = null,
    val selectedPeriodStart: Long = defaultMonthStart(),
    val selectedPeriodEnd: Long = defaultMonthEnd(),
    val selectedPeriodLabel: String = "Mois en cours",
    val driveAccount: DriveAuthAccount? = null,
    val driveNeedsReauth: Boolean = false,
    val driveStatusLabel: String = "Sauvegarde locale uniquement",
    val isCloudBusy: Boolean = false,
    val statusMessage: String? = null,
    val pendingJsonRestore: BackupSummary? = null,
    val pendingDriveRestore: PendingDriveBackupPreview? = null,
    val driveRestoreBlockedAlreadySynced: Boolean = false,
    val driveRestoreNeedsOverwriteConfirm: Boolean = false,
    val pendingDriveConflict: PendingDriveBackupPreview? = null
) {
    companion object {
        fun defaultMonthStart(): Long = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        fun defaultMonthEnd(): Long = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }
}

class JuwayoteViewModel(application: Application) : AndroidViewModel(application) {

    private val db = JuwayoteDatabase.getInstance(application)
    private val repository = JuwayoteRepository(db)
    private val pinManager = SecurityPinManager(application)
    private val settingsStore = SettingsDataStore(application)
    private val jsonBackupManager = JsonBackupManager()
    private val driveAuthManager = GoogleDriveAuthManager(application)
    private val driveBackupManager = GoogleDriveBackupManager(application, driveAuthManager, jsonBackupManager)
    private val pdfGenerator = MonthlyPdfGenerator(application)
    private val analytics = JuwayoteAnalytics(application)

    private val _uiState = MutableStateFlow(JuwayoteUiState())
    val uiState: StateFlow<JuwayoteUiState> = _uiState.asStateFlow()

    private var autoBackupDebounceJob: Job? = null
    private var hasPendingAutoBackup: Boolean = false

    companion object {
        private const val AUTO_BACKUP_DEBOUNCE_MS = 12_000L
    }

    init {
        viewModelScope.launch {
            settingsStore.getOrCreateDeviceId()
        }
        viewModelScope.launch {
            combine(
                settingsStore.settingsFlow,
                repository.observeEntities(),
                repository.observeProducts(),
                repository.observeAllExpenses()
            ) { settings, entities, products, expenses ->
                val account = if (!settings.driveEmail.isNullOrBlank()) {
                    DriveAuthAccount(
                        sub = settings.driveSub ?: settings.driveEmail,
                        email = settings.driveEmail,
                        displayName = settings.driveName ?: settings.driveEmail.substringBefore("@"),
                        photoUrl = settings.drivePhotoUrl
                    )
                } else {
                    null
                }
                val current = _uiState.value
                val derivedStatus = when {
                    account == null -> "Sauvegarde locale uniquement"
                    current.driveNeedsReauth -> "Reconnexion Google requise (données locales intactes)"
                    current.pendingDriveConflict != null -> "Conflit multi-appareils détecté"
                    current.driveStatusLabel == "Sauvegarde locale uniquement" ->
                        if (settings.lastDriveBackupAt > 0L) "Synchronisé avec Google Drive"
                        else "Connecté à Google Drive (appDataFolder)"
                    else -> current.driveStatusLabel
                }
                current.copy(
                    isReady = true,
                    settings = settings,
                    isPinConfigured = pinManager.isPinConfigured(),
                    entities = entities,
                    products = products,
                    expenses = expenses,
                    driveAccount = account,
                    driveStatusLabel = derivedStatus
                )
            }.collect { updated ->
                _uiState.value = updated
                refreshReport()
            }
        }
    }

    /**
     * Au démarrage, vérifie silencieusement que le jeton OAuth du compte mémorisé
     * est toujours valide, sans ouvrir de fenêtre pop-up intempestive.
     */
    fun checkDriveSessionOnStartup() {
        viewModelScope.launch {
            val email = _uiState.value.settings.driveEmail ?: return@launch
            when (val res = driveAuthManager.getValidAccessToken(email)) {
                is AuthFlowResult.Authorized -> {
                    _uiState.update {
                        it.copy(
                            driveNeedsReauth = false,
                            driveStatusLabel = if (it.settings.lastDriveBackupAt > 0L) {
                                "Synchronisé avec Google Drive"
                            } else {
                                "Connecté à Google Drive (appDataFolder)"
                            }
                        )
                    }
                }
                is AuthFlowResult.ResolutionRequired -> {
                    _uiState.update {
                        it.copy(
                            driveNeedsReauth = true,
                            driveStatusLabel = "Session Google expirée — appuie sur « Se reconnecter »"
                        )
                    }
                }
                is AuthFlowResult.Error -> {
                    if (res.isNeedsReauth) {
                        _uiState.update {
                            it.copy(
                                driveNeedsReauth = true,
                                driveStatusLabel = "Reconnexion Google requise"
                            )
                        }
                    }
                }
                AuthFlowResult.Cancelled -> Unit
            }
        }
    }

    fun startGoogleDriveSignIn(onResolutionRequired: (IntentSender) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isCloudBusy = true) }
            val knownEmail = if (_uiState.value.driveNeedsReauth) {
                _uiState.value.settings.driveEmail
            } else {
                null
            }
            val result = driveAuthManager.beginInteractiveSignIn(knownEmail = knownEmail)
            handleAuthFlowResult(result, onResolutionRequired)
        }
    }

    fun handleGoogleAuthActivityResult(resultCode: Int, data: Intent?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isCloudBusy = true) }
            val result = driveAuthManager.handleInteractiveResult(resultCode, data)
            handleAuthFlowResult(result, onResolutionRequired = null)
        }
    }

    private suspend fun handleAuthFlowResult(
        result: AuthFlowResult,
        onResolutionRequired: ((IntentSender) -> Unit)?
    ) {
        when (result) {
            is AuthFlowResult.Authorized -> {
                val existingSettings = _uiState.value.settings
                val resolvedAccount = result.account ?: existingSettings.driveEmail?.let { email ->
                    DriveAuthAccount(
                        sub = existingSettings.driveSub ?: email,
                        email = email,
                        displayName = existingSettings.driveName ?: email.substringBefore("@"),
                        photoUrl = existingSettings.drivePhotoUrl
                    )
                }

                if (resolvedAccount == null) {
                    _uiState.update {
                        it.copy(
                            isCloudBusy = false,
                            driveNeedsReauth = true,
                            driveStatusLabel = "Profil Google introuvable"
                        )
                    }
                    setMessage("Impossible de lire l'adresse email du compte Google. Vérifie ta connexion.")
                    return
                }

                settingsStore.saveDriveAccount(
                    sub = resolvedAccount.sub,
                    email = resolvedAccount.email,
                    name = resolvedAccount.displayName,
                    photoUrl = resolvedAccount.photoUrl
                )
                _uiState.update {
                    it.copy(
                        isCloudBusy = false,
                        driveNeedsReauth = false,
                        driveStatusLabel = "Connecté à Google Drive (${resolvedAccount.email})"
                    )
                }
                analytics.logCloudBackupAction("drive_sign_in")
                setMessage("Compte Google connecté : ${resolvedAccount.email}")

                // Si l'appareil est neuf (aucune dépense locale), on propose automatiquement de restaurer depuis appDataFolder
                if (!repository.hasLocalExpenses()) {
                    checkAndRequestDriveRestore(silentIfNotFound = true)
                }
            }

            is AuthFlowResult.ResolutionRequired -> {
                _uiState.update { it.copy(isCloudBusy = false) }
                if (onResolutionRequired != null) {
                    onResolutionRequired(result.intentSender)
                } else {
                    _uiState.update { it.copy(driveNeedsReauth = true) }
                    setMessage("Consentement Google Drive requis.")
                }
            }

            AuthFlowResult.Cancelled -> {
                _uiState.update { it.copy(isCloudBusy = false) }
                setMessage("Connexion Google annulée. Tes données restent enregistrées localement.")
            }

            is AuthFlowResult.Error -> {
                _uiState.update {
                    it.copy(
                        isCloudBusy = false,
                        driveNeedsReauth = result.isNeedsReauth,
                        driveStatusLabel = if (result.isNeedsReauth) {
                            "Reconnexion Google requise"
                        } else {
                            it.driveStatusLabel
                        }
                    )
                }
                setMessage(result.message)
            }
        }
    }

    fun toggleAutoDriveBackup(enabled: Boolean) {
        markUserActivity()
        viewModelScope.launch {
            settingsStore.updateAutoDriveBackup(enabled)
            setMessage(
                if (enabled) "Sauvegarde automatique Google Drive activée."
                else "Sauvegarde automatique Google Drive mise en pause."
            )
        }
    }

    fun signOutGoogleDrive() {
        autoBackupDebounceJob?.cancel()
        hasPendingAutoBackup = false
        viewModelScope.launch {
            driveAuthManager.clearSessionCache()
            settingsStore.clearDriveAccount()
            _uiState.update {
                it.copy(
                    driveAccount = null,
                    driveNeedsReauth = false,
                    driveStatusLabel = "Sauvegarde locale uniquement",
                    pendingDriveConflict = null,
                    pendingDriveRestore = null,
                    driveRestoreBlockedAlreadySynced = false,
                    driveRestoreNeedsOverwriteConfirm = false
                )
            }
            setMessage("Compte Google déconnecté. Tes données locales restent intactes.")
        }
    }

    fun backupToGoogleDrive(forceOverwriteRemote: Boolean = false) {
        viewModelScope.launch {
            performDriveBackup(isAutomatic = false, forceOverwriteRemote = forceOverwriteRemote)
        }
    }

    /**
     * Planifie une sauvegarde automatique avec anti-rebond (debounce de 12s)
     * afin de regrouper plusieurs saisies consécutives en un seul PATCH Drive.
     */
    private fun scheduleAutoDriveBackup() {
        val state = _uiState.value
        if (state.driveAccount == null || !state.settings.autoDriveBackupEnabled || state.driveNeedsReauth) {
            return
        }
        hasPendingAutoBackup = true
        autoBackupDebounceJob?.cancel()
        autoBackupDebounceJob = viewModelScope.launch {
            delay(AUTO_BACKUP_DEBOUNCE_MS)
            if (hasPendingAutoBackup) {
                performDriveBackup(isAutomatic = true, forceOverwriteRemote = false)
            }
        }
    }

    /**
     * Appelé lorsque l'application passe en arrière-plan (ON_STOP) :
     * verrouille immédiatement l'historique et déclenche la sauvegarde si des modifications
     * sont en attente de debounce.
     */
    fun onAppBackgrounded() {
        forceLockHistory()
        val state = _uiState.value
        if (
            hasPendingAutoBackup &&
            state.driveAccount != null &&
            state.settings.autoDriveBackupEnabled &&
            !state.driveNeedsReauth
        ) {
            autoBackupDebounceJob?.cancel()
            viewModelScope.launch {
                performDriveBackup(isAutomatic = true, forceOverwriteRemote = false)
            }
        }
    }

    private suspend fun performDriveBackup(
        isAutomatic: Boolean,
        forceOverwriteRemote: Boolean
    ) {
        val state = _uiState.value
        val email = state.settings.driveEmail ?: return
        val deviceId = state.settings.deviceId.ifBlank { settingsStore.getOrCreateDeviceId() }

        hasPendingAutoBackup = false
        if (!isAutomatic) {
            _uiState.update {
                it.copy(
                    isCloudBusy = true,
                    driveStatusLabel = "Sauvegarde vers Google Drive en cours..."
                )
            }
        } else {
            _uiState.update { it.copy(driveStatusLabel = "Sauvegarde automatique...") }
        }

        val payload = repository.exportLocalBackupPayload(
            usdToCdfRate = state.settings.usdToCdfRate,
            deviceId = deviceId,
            deviceName = buildDeviceLabel(),
            updatedAt = System.currentTimeMillis()
        )

        val uploadResult = driveBackupManager.uploadBackup(
            knownEmail = email,
            payload = payload,
            cachedFileId = state.settings.lastDriveBackupFileId,
            lastSyncedRemoteUpdatedAt = state.settings.lastSyncedRemoteUpdatedAt,
            forceOverwriteRemote = forceOverwriteRemote
        )

        when (uploadResult) {
            is DriveUploadResult.Success -> {
                settingsStore.recordSuccessfulDriveSync(
                    fileId = uploadResult.fileId,
                    remoteUpdatedAt = uploadResult.updatedAt,
                    signature = uploadResult.signature
                )
                _uiState.update {
                    it.copy(
                        isCloudBusy = false,
                        driveNeedsReauth = false,
                        pendingDriveConflict = null,
                        driveStatusLabel = if (uploadResult.alreadyUpToDate) {
                            "Déjà à jour sur Google Drive"
                        } else {
                            "Sauvegardé sur Google Drive"
                        }
                    )
                }
                if (!isAutomatic) {
                    analytics.logCloudBackupAction(if (uploadResult.alreadyUpToDate) "already_up_to_date" else "drive_upload")
                    setMessage(
                        if (uploadResult.alreadyUpToDate) {
                            "Ta sauvegarde Google Drive est déjà à jour."
                        } else {
                            "Sauvegarde enregistrée dans Google Drive (appDataFolder)."
                        }
                    )
                }
            }

            is DriveUploadResult.ConflictDetected -> {
                _uiState.update {
                    it.copy(
                        isCloudBusy = false,
                        driveStatusLabel = "Conflit détecté avec un autre appareil",
                        pendingDriveConflict = PendingDriveBackupPreview(
                            fileId = uploadResult.remoteFileId,
                            modifiedTimeIso = uploadResult.remoteModifiedTimeIso,
                            summary = uploadResult.remoteSummary
                        )
                    )
                }
                setMessage(
                    "Une sauvegarde plus récente d'un autre appareil existe sur Google Drive. Choisis comment résoudre."
                )
            }

            is DriveUploadResult.NeedsReauth -> {
                _uiState.update {
                    it.copy(
                        isCloudBusy = false,
                        driveNeedsReauth = true,
                        driveStatusLabel = "Session Google expirée — appuie sur « Se reconnecter »"
                    )
                }
                if (!isAutomatic) {
                    setMessage(uploadResult.message)
                }
            }

            is DriveUploadResult.Error -> {
                _uiState.update {
                    it.copy(
                        isCloudBusy = false,
                        driveStatusLabel = if (uploadResult.isOffline) {
                            "Hors ligne (données en sécurité localement)"
                        } else {
                            "Échec sauvegarde Drive"
                        }
                    )
                }
                if (!isAutomatic) {
                    setMessage(uploadResult.message)
                }
            }
        }
    }

    fun checkAndRequestDriveRestore(silentIfNotFound: Boolean = false) {
        viewModelScope.launch {
            val email = _uiState.value.settings.driveEmail ?: run {
                setMessage("Connecte d'abord un compte Google.")
                return@launch
            }
            _uiState.update { it.copy(isCloudBusy = true) }
            val res = driveBackupManager.downloadLatestBackup(email)
            _uiState.update { it.copy(isCloudBusy = false) }

            when (res) {
                is DriveDownloadResult.Found -> {
                    val localSig = repository.getLocalDataSignature(_uiState.value.settings.usdToCdfRate)
                    val hasLocal = repository.hasLocalExpenses()

                    if (res.summary.contentSignature == localSig) {
                        settingsStore.recordSuccessfulDriveSync(
                            fileId = res.fileId,
                            remoteUpdatedAt = res.summary.payload.updatedAt,
                            signature = localSig
                        )
                        _uiState.update {
                            it.copy(
                                driveRestoreBlockedAlreadySynced = !silentIfNotFound,
                                pendingDriveRestore = null,
                                driveNeedsReauth = false
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                pendingDriveRestore = PendingDriveBackupPreview(
                                    fileId = res.fileId,
                                    modifiedTimeIso = res.modifiedTimeIso,
                                    summary = res.summary
                                ),
                                driveRestoreBlockedAlreadySynced = false,
                                driveRestoreNeedsOverwriteConfirm = hasLocal,
                                driveNeedsReauth = false
                            )
                        }
                    }
                }

                DriveDownloadResult.NotFound -> {
                    settingsStore.clearRemoteFileReference()
                    if (!silentIfNotFound) {
                        setMessage("Aucune sauvegarde trouvée dans l'espace caché Google Drive (appDataFolder).")
                    }
                }

                is DriveDownloadResult.NeedsReauth -> {
                    _uiState.update {
                        it.copy(
                            driveNeedsReauth = true,
                            driveStatusLabel = "Session Google expirée — appuie sur « Se reconnecter »"
                        )
                    }
                    setMessage(res.message)
                }

                is DriveDownloadResult.Error -> {
                    if (!silentIfNotFound) {
                        setMessage(res.message)
                    }
                }
            }
        }
    }

    fun confirmDriveRestore(mode: RestoreMode) {
        val preview = _uiState.value.pendingDriveRestore ?: _uiState.value.pendingDriveConflict ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isCloudBusy = true) }
            repository.restoreFromBackup(preview.summary, mode)
            val newLocalSig = repository.getLocalDataSignature(_uiState.value.settings.usdToCdfRate)
            settingsStore.recordSuccessfulDriveSync(
                fileId = preview.fileId,
                remoteUpdatedAt = preview.summary.payload.updatedAt,
                signature = newLocalSig
            )
            analytics.logCloudBackupAction("drive_restore", mode.name)
            _uiState.update {
                it.copy(
                    isCloudBusy = false,
                    pendingDriveRestore = null,
                    pendingDriveConflict = null,
                    driveRestoreNeedsOverwriteConfirm = false,
                    driveStatusLabel = "Données restaurées depuis Google Drive"
                )
            }
            refreshReport()
            setMessage("Données restaurées depuis Google Drive (${if (mode == RestoreMode.MERGE) "Fusion" else "Remplacement"}). ")
        }
    }

    fun dismissDriveDialogs() {
        _uiState.update {
            it.copy(
                pendingDriveRestore = null,
                pendingDriveConflict = null,
                driveRestoreBlockedAlreadySynced = false,
                driveRestoreNeedsOverwriteConfirm = false
            )
        }
    }

    fun logInitialScreenView() {
        analytics.logScreenView(_uiState.value.currentTab.name)
    }

    fun selectTab(tab: AppDestination) {
        pinManager.recordActivityTimestamp()
        _uiState.update {
            it.copy(
                currentTab = tab,
                rankingDetail = if (tab == AppDestination.REPORTS) it.rankingDetail else null
            )
        }
        analytics.logScreenView(tab.name)
        if (tab == AppDestination.REPORTS) refreshReport()
    }

    fun markUserActivity() {
        pinManager.recordActivityTimestamp()
    }

    fun verifyPin(pin: String): Boolean = pinManager.verifyPin(pin)

    fun unlockHistory(pin: String): Boolean {
        val ok = verifyPin(pin)
        if (ok) {
            _uiState.update { it.copy(isHistoryUnlocked = true, currentTab = AppDestination.HISTORY) }
            analytics.logScreenView(AppDestination.HISTORY.name)
            analytics.logPinAction("unlock_history")
        }
        return ok
    }

    fun lockOnBackgroundOrTimeout() {
        if (pinManager.shouldAutoLock()) {
            _uiState.update { it.copy(isHistoryUnlocked = false) }
        }
    }

    fun forceLockHistory() {
        _uiState.update { it.copy(isHistoryUnlocked = false) }
    }

    fun completeOnboarding(
        currency: CurrencyCode,
        rate: Double,
        pin: String,
        initialEntities: List<String>,
        initialProducts: List<String>
    ) {
        viewModelScope.launch {
            if (!pinManager.savePin(pin)) {
                setMessage("Le code PIN doit contenir exactement 4 caractères.")
                return@launch
            }
            initialEntities.filter { it.isNotBlank() }.forEach { repository.addEntity(it) }
            initialProducts.filter { it.isNotBlank() }.forEach { repository.addProduct(it) }
            settingsStore.completeInitialSetup(currency, rate)
            NotificationScheduler.scheduleAll(
                getApplication(),
                dailyEnabled = true,
                morning7amEnabled = true
            )
            _uiState.update { it.copy(isPinConfigured = true) }
            analytics.logOnboardingCompleted(currency.name)
            setMessage("Karibu sur Juwayote ! Configuration terminée.")
        }
    }

    fun addExpense(
        amount: Double,
        currency: CurrencyCode,
        entityId: Long,
        productId: Long,
        timestamp: Long,
        note: String
    ) {
        markUserActivity()
        viewModelScope.launch {
            repository.addExpense(amount, currency, entityId, productId, timestamp, note)
            analytics.logExpenseRecorded(currency.name)
            setMessage("Sortie enregistrée hors ligne (Asante !).")
            scheduleAutoDriveBackup()
        }
    }

    fun addEntity(name: String) {
        markUserActivity()
        viewModelScope.launch {
            if (name.isNotBlank()) {
                repository.addEntity(name)
                setMessage("Entité « ${name.trim()} » ajoutée.")
                scheduleAutoDriveBackup()
            }
        }
    }

    fun addProduct(name: String) {
        markUserActivity()
        viewModelScope.launch {
            if (name.isNotBlank()) {
                repository.addProduct(name)
                setMessage("Produit/Motif « ${name.trim()} » ajouté.")
                scheduleAutoDriveBackup()
            }
        }
    }

    suspend fun prepareDeleteTarget(type: DeleteTargetType, id: Long, label: String): PendingDeleteTarget {
        val count = when (type) {
            DeleteTargetType.EXPENSE -> 1
            DeleteTargetType.ENTITY -> repository.countExpensesForEntity(id)
            DeleteTargetType.PRODUCT -> repository.countExpensesForProduct(id)
        }
        return PendingDeleteTarget(type, id, label, count)
    }

    fun confirmDeleteTarget(target: PendingDeleteTarget) {
        markUserActivity()
        viewModelScope.launch {
            when (target.type) {
                DeleteTargetType.EXPENSE -> repository.deleteExpense(target.id)
                DeleteTargetType.ENTITY -> repository.deleteEntityAndLinkedData(target.id)
                DeleteTargetType.PRODUCT -> repository.deleteProductAndLinkedData(target.id)
            }
            setMessage("Suppression définitive effectuée.")
            scheduleAutoDriveBackup()
        }
    }

    fun updatePeriod(startMillis: Long, endMillis: Long, label: String) {
        markUserActivity()
        _uiState.update {
            it.copy(
                selectedPeriodStart = startMillis,
                selectedPeriodEnd = endMillis,
                selectedPeriodLabel = label,
                rankingDetail = null
            )
        }
        refreshReport()
    }

    fun refreshReport() {
        viewModelScope.launch {
            val state = _uiState.value
            val report = repository.buildPeriodReport(
                startMillis = state.selectedPeriodStart,
                endMillis = state.selectedPeriodEnd,
                usdToCdfRate = state.settings.usdToCdfRate
            )
            val currentDetail = state.rankingDetail
            if (currentDetail != null) {
                val ops = when (currentDetail.category) {
                    RankingCategory.ENTITY -> repository.getEntityExpensesForPeriod(
                        entityId = currentDetail.row.id,
                        startMillis = state.selectedPeriodStart,
                        endMillis = state.selectedPeriodEnd
                    )
                    RankingCategory.PRODUCT -> repository.getProductExpensesForPeriod(
                        productId = currentDetail.row.id,
                        startMillis = state.selectedPeriodStart,
                        endMillis = state.selectedPeriodEnd
                    )
                }
                val refreshedRow = when (currentDetail.category) {
                    RankingCategory.ENTITY -> report.entityRankings.firstOrNull { it.id == currentDetail.row.id }
                    RankingCategory.PRODUCT -> report.productRankings.firstOrNull { it.id == currentDetail.row.id }
                } ?: currentDetail.row
                _uiState.update {
                    it.copy(
                        reportData = report,
                        rankingDetail = currentDetail.copy(
                            row = refreshedRow,
                            periodLabel = state.selectedPeriodLabel,
                            operations = ops,
                            isLoading = false
                        )
                    )
                }
            } else {
                _uiState.update { it.copy(reportData = report) }
            }
        }
    }

    fun openRankingDetail(category: RankingCategory, rank: Int, row: RankingRow) {
        markUserActivity()
        val state = _uiState.value
        _uiState.update {
            it.copy(
                rankingDetail = RankingDetailState(
                    category = category,
                    rank = rank,
                    row = row,
                    periodLabel = state.selectedPeriodLabel,
                    operations = emptyList(),
                    isLoading = true
                )
            )
        }
        viewModelScope.launch {
            val ops = when (category) {
                RankingCategory.ENTITY -> repository.getEntityExpensesForPeriod(
                    entityId = row.id,
                    startMillis = state.selectedPeriodStart,
                    endMillis = state.selectedPeriodEnd
                )
                RankingCategory.PRODUCT -> repository.getProductExpensesForPeriod(
                    productId = row.id,
                    startMillis = state.selectedPeriodStart,
                    endMillis = state.selectedPeriodEnd
                )
            }
            _uiState.update { current ->
                val detail = current.rankingDetail
                if (detail != null && detail.category == category && detail.row.id == row.id) {
                    current.copy(rankingDetail = detail.copy(operations = ops, isLoading = false))
                } else {
                    current
                }
            }
        }
    }

    fun closeRankingDetail() {
        markUserActivity()
        _uiState.update { it.copy(rankingDetail = null) }
    }

    fun generateAndExportPdf(activityContext: Context, printDirectly: Boolean) {
        markUserActivity()
        viewModelScope.launch {
            val state = _uiState.value
            val report = state.reportData ?: return@launch
            val file: File = pdfGenerator.generatePdf(
                report = report,
                periodTitle = state.selectedPeriodLabel,
                usdToCdfRate = state.settings.usdToCdfRate
            )
            if (printDirectly) {
                pdfGenerator.printPdfDirectly(activityContext, file)
            } else {
                pdfGenerator.sharePdf(file)
            }
            analytics.logPdfExported(if (printDirectly) "print" else "share")
        }
    }

    fun updateSettings(currency: CurrencyCode, rate: Double, dailyNotif: Boolean, morning7am: Boolean) {
        markUserActivity()
        viewModelScope.launch {
            settingsStore.updateCurrencyAndRate(currency, rate)
            settingsStore.updateNotifications(dailyNotif, morning7am)
            NotificationScheduler.scheduleAll(getApplication(), dailyNotif, morning7am)
            setMessage("Préférences enregistrées.")
            scheduleAutoDriveBackup()
        }
    }

    fun changePin(oldPin: String, newPin: String): Boolean {
        val ok = pinManager.changePin(oldPin, newPin)
        if (ok) analytics.logPinAction("change")
        setMessage(
            if (ok) "Code PIN mis à jour."
            else "Ancien PIN incorrect ou nouveau PIN invalide (4 caractères requis)."
        )
        return ok
    }

    fun resetPinControlled(newPin: String): Boolean {
        val ok = pinManager.resetPinControlled(newPin)
        if (ok) analytics.logPinAction("controlled_reset")
        setMessage(
            if (ok) "Code PIN réinitialisé de manière encadrée."
            else "Le nouveau code PIN doit contenir exactement 4 caractères."
        )
        return ok
    }

    suspend fun buildBackupJsonString(): String {
        val state = _uiState.value
        val deviceId = state.settings.deviceId.ifBlank { settingsStore.getOrCreateDeviceId() }
        val payload = repository.exportLocalBackupPayload(
            usdToCdfRate = state.settings.usdToCdfRate,
            deviceId = deviceId,
            deviceName = buildDeviceLabel()
        )
        return jsonBackupManager.serialize(payload)
    }

    fun parseLocalJsonForRestore(rawJson: String) {
        runCatching { jsonBackupManager.parseAndSummarize(rawJson) }
            .onSuccess { summary -> _uiState.update { it.copy(pendingJsonRestore = summary) } }
            .onFailure { setMessage("Fichier JSON invalide : ${it.localizedMessage}") }
    }

    fun logJsonExported(action: String) {
        analytics.logJsonBackupAction(action)
    }

    fun confirmLocalJsonRestore(mode: RestoreMode) {
        val summary = _uiState.value.pendingJsonRestore ?: return
        viewModelScope.launch {
            repository.restoreFromBackup(summary, mode)
            analytics.logJsonBackupAction("restore", mode.name)
            _uiState.update { it.copy(pendingJsonRestore = null) }
            setMessage(
                "Restauration JSON (${if (mode == RestoreMode.MERGE) "Fusion" else "Remplacement"}) réussie."
            )
            scheduleAutoDriveBackup()
        }
    }

    fun dismissLocalJsonRestore() {
        _uiState.update { it.copy(pendingJsonRestore = null) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun setMessage(msg: String) {
        _uiState.update { it.copy(statusMessage = msg) }
    }

    private fun buildDeviceLabel(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        return if (model.startsWith(manufacturer, ignoreCase = true)) {
            model.ifBlank { "Android" }
        } else {
            "$manufacturer $model".trim().ifBlank { "Android" }
        }
    }
}
