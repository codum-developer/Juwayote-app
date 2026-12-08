package com.example.ui

import android.app.Activity
import android.app.Application
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.backup.BackupSummary
import com.example.data.backup.FirebaseAccountInfo
import com.example.data.backup.FirebaseSyncManager
import com.example.data.backup.JsonBackupManager
import com.example.data.backup.JuwayoteAnalytics
import com.example.data.backup.RestoreMode
import com.example.data.local.CurrencyCode
import com.example.data.local.ExpenseWithDetails
import com.example.data.local.JuwayoteDatabase
import com.example.data.local.PersonEntity
import com.example.data.local.ProductEntity
import com.example.data.preferences.SecurityPinManager
import com.example.data.preferences.SettingsDataStore
import com.example.data.preferences.UserSettings
import com.example.data.repository.JuwayoteRepository
import com.example.data.repository.PeriodReportData
import com.example.pdf.MonthlyPdfGenerator
import com.example.workers.NotificationScheduler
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
    val selectedPeriodStart: Long = defaultMonthStart(),
    val selectedPeriodEnd: Long = defaultMonthEnd(),
    val selectedPeriodLabel: String = "Mois en cours",
    val firebaseAccount: FirebaseAccountInfo? = null,
    val isCloudBusy: Boolean = false,
    val statusMessage: String? = null,
    val pendingJsonRestore: BackupSummary? = null,
    val pendingCloudRestore: BackupSummary? = null,
    val cloudRestoreBlockedAlreadySynced: Boolean = false,
    val cloudRestoreNeedsOverwriteConfirm: Boolean = false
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
    private val firebaseSync = FirebaseSyncManager(application)
    private val pdfGenerator = MonthlyPdfGenerator(application)
    private val analytics = JuwayoteAnalytics(application)

    private val _uiState = MutableStateFlow(JuwayoteUiState())
    val uiState: StateFlow<JuwayoteUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                settingsStore.settingsFlow,
                repository.observeEntities(),
                repository.observeProducts(),
                repository.observeAllExpenses(),
                firebaseSync.observeAccountState()
            ) { settings, entities, products, expenses, account ->
                _uiState.value.copy(
                    isReady = true,
                    settings = settings,
                    isPinConfigured = pinManager.isPinConfigured(),
                    entities = entities,
                    products = products,
                    expenses = expenses,
                    firebaseAccount = account
                )
            }.collect { updated ->
                _uiState.value = updated
                refreshReport()
            }
        }
    }

    fun attemptSilentGoogleSignIn(context: Context) {
        val cm = CredentialManager.create(context)
        firebaseSync.attemptAutoSignIn(context, cm, viewModelScope) { account ->
            if (account != null) {
                _uiState.update { it.copy(firebaseAccount = account) }
            }
        }
    }

    fun signInWithGoogle(activity: Activity) {
        val cm = CredentialManager.create(activity)
        viewModelScope.launch {
            _uiState.update { it.copy(isCloudBusy = true) }
            val res = firebaseSync.signInInteractive(activity, cm)
            _uiState.update { it.copy(isCloudBusy = false) }
            res.onSuccess { info ->
                _uiState.update { it.copy(firebaseAccount = info) }
                analytics.logCloudBackupAction("google_sign_in")
                setMessage("Compte Google associé à Firebase (Juwayote) : ${info.email}")
            }.onFailure { err ->
                if (err is GetCredentialCancellationException) {
                    setMessage("Connexion Google annulée. Réessaie quand tu veux.")
                } else {
                    setMessage("Connexion Google impossible : ${err.localizedMessage ?: "erreur inconnue"}")
                }
            }
        }
    }

    fun signOutFirebase(context: Context) {
        val cm = CredentialManager.create(context)
        viewModelScope.launch {
            firebaseSync.signOut(cm)
            _uiState.update { it.copy(firebaseAccount = null) }
            setMessage("Compte Google déconnecté.")
        }
    }

    fun logInitialScreenView() {
        analytics.logScreenView(_uiState.value.currentTab.name)
    }

    fun selectTab(tab: AppDestination) {
        pinManager.recordActivityTimestamp()
        _uiState.update { it.copy(currentTab = tab) }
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
        }
    }

    fun addEntity(name: String) {
        markUserActivity()
        viewModelScope.launch {
            if (name.isNotBlank()) {
                repository.addEntity(name)
                setMessage("Entité « ${name.trim()} » ajoutée.")
            }
        }
    }

    fun addProduct(name: String) {
        markUserActivity()
        viewModelScope.launch {
            if (name.isNotBlank()) {
                repository.addProduct(name)
                setMessage("Produit/Motif « ${name.trim()} » ajouté.")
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
        }
    }

    fun updatePeriod(startMillis: Long, endMillis: Long, label: String) {
        markUserActivity()
        _uiState.update {
            it.copy(
                selectedPeriodStart = startMillis,
                selectedPeriodEnd = endMillis,
                selectedPeriodLabel = label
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
            _uiState.update { it.copy(reportData = report) }
        }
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
        val payload = repository.exportLocalBackupPayload(_uiState.value.settings.usdToCdfRate)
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
        }
    }

    fun dismissLocalJsonRestore() {
        _uiState.update { it.copy(pendingJsonRestore = null) }
    }

    fun backupToFirebase() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCloudBusy = true) }
            val payload = repository.exportLocalBackupPayload(_uiState.value.settings.usdToCdfRate)
            val result = firebaseSync.uploadBackup(payload)
            _uiState.update { it.copy(isCloudBusy = false) }
            result.onSuccess {
                analytics.logCloudBackupAction("upload")
                setMessage("Sauvegarde envoyée sur Firebase (Juwayote).")
            }.onFailure { err ->
                setMessage("Échec de la sauvegarde Cloud : ${err.localizedMessage ?: "erreur réseau"}")
            }
        }
    }

    /**
     * Vérifie d'abord si les données Cloud ne sont pas déjà disponibles localement avant
     * d'autoriser la restauration, et exige confirmation si des données locales existent déjà.
     */
    fun checkAndRequestCloudRestore() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCloudBusy = true) }
            val res = firebaseSync.downloadLatestBackupSummary()
            _uiState.update { it.copy(isCloudBusy = false) }

            res.onFailure { err ->
                setMessage("Erreur lors de la vérification Cloud : ${err.localizedMessage ?: "erreur réseau"}")
            }.onSuccess { summary ->
                if (summary == null) {
                    setMessage("Aucune sauvegarde trouvée sur votre compte Firebase.")
                    return@onSuccess
                }
                val localSig = repository.getLocalDataSignature(_uiState.value.settings.usdToCdfRate)
                val hasLocal = repository.hasLocalExpenses()

                if (summary.contentSignature == localSig) {
                    _uiState.update {
                        it.copy(
                            cloudRestoreBlockedAlreadySynced = true,
                            pendingCloudRestore = null
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            pendingCloudRestore = summary,
                            cloudRestoreBlockedAlreadySynced = false,
                            cloudRestoreNeedsOverwriteConfirm = hasLocal
                        )
                    }
                }
            }
        }
    }

    fun confirmCloudRestore(mode: RestoreMode) {
        val summary = _uiState.value.pendingCloudRestore ?: return
        viewModelScope.launch {
            repository.restoreFromBackup(summary, mode)
            analytics.logCloudBackupAction("restore", mode.name)
            _uiState.update {
                it.copy(
                    pendingCloudRestore = null,
                    cloudRestoreNeedsOverwriteConfirm = false
                )
            }
            setMessage("Données restaurées depuis Firebase.")
        }
    }

    fun dismissCloudRestoreDialogs() {
        _uiState.update {
            it.copy(
                pendingCloudRestore = null,
                cloudRestoreBlockedAlreadySynced = false,
                cloudRestoreNeedsOverwriteConfirm = false
            )
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun setMessage(msg: String) {
        _uiState.update { it.copy(statusMessage = msg) }
    }
}
