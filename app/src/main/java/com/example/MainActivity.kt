package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppDestination
import com.example.ui.DeleteTargetType
import com.example.ui.JuwayoteViewModel
import com.example.ui.PendingDeleteTarget
import com.example.ui.components.AnimatedBottomBar
import com.example.ui.components.PinVerificationDialog
import com.example.ui.components.SecureCascadeDeleteFlow
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.JuwayotePalette
import com.example.ui.theme.JuwayoteTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: JuwayoteViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            JuwayoteTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val snackbarHostState = remember { SnackbarHostState() }

                val notifPermissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { /* Fallback géré proprement dans NotificationWorkers */ }

                // Lanceur officiel Android pour afficher la fenêtre de consentement Google OAuth (AuthorizationClient)
                val googleAuthLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.StartIntentSenderForResult()
                ) { activityResult ->
                    viewModel.handleGoogleAuthActivityResult(
                        resultCode = activityResult.resultCode,
                        data = activityResult.data
                    )
                }

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    viewModel.checkDriveSessionOnStartup()
                }

                LaunchedEffect(state.isReady, state.settings.isSetupComplete) {
                    if (state.isReady && state.settings.isSetupComplete) {
                        viewModel.logInitialScreenView()
                    }
                }

                // Verrouillage automatique du PIN et déclenchement d'une sauvegarde en attente lors du passage en arrière-plan
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                            Lifecycle.Event.ON_START -> viewModel.lockOnBackgroundOrTimeout()
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                // Vérification périodique d'inactivité (2 minutes)
                LaunchedEffect(state.isHistoryUnlocked) {
                    while (state.isHistoryUnlocked) {
                        delay(30_000L)
                        viewModel.lockOnBackgroundOrTimeout()
                    }
                }

                LaunchedEffect(state.statusMessage) {
                    state.statusMessage?.let { msg ->
                        snackbarHostState.showSnackbar(msg)
                        viewModel.clearMessage()
                    }
                }

                val exportJsonLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("application/json")
                ) { uri ->
                    if (uri != null) {
                        scope.launch {
                            val json = viewModel.buildBackupJsonString()
                            context.contentResolver.openOutputStream(uri)?.use { out ->
                                out.write(json.toByteArray(Charsets.UTF_8))
                            }
                            viewModel.logJsonExported("export_saf")
                            snackbarHostState.showSnackbar("Sauvegarde JSON exportée avec succès.")
                        }
                    }
                }

                val importJsonLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        if (!raw.isNullOrBlank()) viewModel.parseLocalJsonForRestore(raw)
                    }
                }

                var showHistoryPinDialog by remember { mutableStateOf(false) }
                var pendingDeleteTarget by remember { mutableStateOf<PendingDeleteTarget?>(null) }

                // Retour système propre vers l'écran principal Sorties depuis les onglets secondaires
                BackHandler(
                    enabled = state.currentTab != AppDestination.HOME &&
                        state.settings.isSetupComplete &&
                        state.rankingDetail == null
                ) {
                    viewModel.selectTab(AppDestination.HOME)
                }

                if (!state.isReady) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(JuwayotePalette.BgPageSolid)
                    )
                } else if (!state.settings.isSetupComplete || !state.isPinConfigured) {
                    OnboardingScreen(onCompleteSetup = viewModel::completeOnboarding)
                } else {
                    Scaffold(
                        containerColor = JuwayotePalette.BgPageSolid,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            AnimatedBottomBar(
                                currentTab = state.currentTab,
                                onSelect = { tab ->
                                    if (tab == AppDestination.HISTORY && !state.isHistoryUnlocked) {
                                        showHistoryPinDialog = true
                                    } else {
                                        viewModel.selectTab(tab)
                                    }
                                }
                            )
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .consumeWindowInsets(innerPadding)
                                .imePadding()
                        ) {
                            AnimatedContent(
                                targetState = state.currentTab,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "tabTransition"
                            ) { tab ->
                                when (tab) {
                                    AppDestination.HOME -> HomeScreen(
                                        state = state,
                                        onAddExpense = viewModel::addExpense,
                                        onQuickAddEntity = viewModel::addEntity,
                                        onQuickAddProduct = viewModel::addProduct
                                    )
                                    AppDestination.HISTORY -> HistoryScreen(
                                        isUnlocked = state.isHistoryUnlocked,
                                        expenses = state.expenses,
                                        onRequestUnlock = { showHistoryPinDialog = true },
                                        onLockNow = viewModel::forceLockHistory,
                                        onRequestDeleteExpense = { exp ->
                                            pendingDeleteTarget = PendingDeleteTarget(
                                                type = DeleteTargetType.EXPENSE,
                                                id = exp.id,
                                                label = "${exp.amount} ${exp.currency.symbol} (${exp.productName})",
                                                linkedExpensesCount = 1
                                            )
                                        }
                                    )
                                    AppDestination.REPORTS -> ReportsScreen(
                                        state = state,
                                        onSelectPeriod = viewModel::updatePeriod,
                                        onOpenRankingDetail = viewModel::openRankingDetail,
                                        onCloseRankingDetail = viewModel::closeRankingDetail,
                                        onSharePdf = { viewModel.generateAndExportPdf(this@MainActivity, printDirectly = false) },
                                        onPrintPdf = { viewModel.generateAndExportPdf(this@MainActivity, printDirectly = true) }
                                    )
                                    AppDestination.SETTINGS -> SettingsScreen(
                                        state = state,
                                        onSaveSettings = viewModel::updateSettings,
                                        onChangePin = viewModel::changePin,
                                        onResetPinControlled = viewModel::resetPinControlled,
                                        onRequestDeleteEntity = { ent ->
                                            scope.launch {
                                                pendingDeleteTarget = viewModel.prepareDeleteTarget(
                                                    DeleteTargetType.ENTITY,
                                                    ent.id,
                                                    ent.name
                                                )
                                            }
                                        },
                                        onRequestDeleteProduct = { prod ->
                                            scope.launch {
                                                pendingDeleteTarget = viewModel.prepareDeleteTarget(
                                                    DeleteTargetType.PRODUCT,
                                                    prod.id,
                                                    prod.name
                                                )
                                            }
                                        },
                                        onExportJsonSaf = {
                                            exportJsonLauncher.launch("juwayote_backup_${System.currentTimeMillis()}.json")
                                        },
                                        onShareJsonFallback = {
                                            scope.launch {
                                                val json = viewModel.buildBackupJsonString()
                                                val backupDir = File(context.cacheDir, "backups").apply { mkdirs() }
                                                val file = File(backupDir, "juwayote_backup_${System.currentTimeMillis()}.json")
                                                file.writeText(json, Charsets.UTF_8)
                                                val uri = FileProvider.getUriForFile(
                                                    context,
                                                    "${context.packageName}.fileprovider",
                                                    file
                                                )
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "application/json"
                                                    putExtra(Intent.EXTRA_STREAM, uri)
                                                    putExtra(Intent.EXTRA_SUBJECT, "Sauvegarde JSON Juwayote")
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                viewModel.logJsonExported("share_fallback")
                                                context.startActivity(
                                                    Intent.createChooser(shareIntent, "Partager la sauvegarde JSON")
                                                )
                                            }
                                        },
                                        onImportJsonSaf = {
                                            importJsonLauncher.launch(arrayOf("application/json", "text/plain"))
                                        },
                                        onStartGoogleDriveSignIn = {
                                            viewModel.startGoogleDriveSignIn { intentSender ->
                                                googleAuthLauncher.launch(
                                                    IntentSenderRequest.Builder(intentSender).build()
                                                )
                                            }
                                        },
                                        onToggleAutoDriveBackup = viewModel::toggleAutoDriveBackup,
                                        onBackupToDriveNow = { viewModel.backupToGoogleDrive(forceOverwriteRemote = false) },
                                        onForceOverwriteDriveBackup = { viewModel.backupToGoogleDrive(forceOverwriteRemote = true) },
                                        onRequestDriveRestore = { viewModel.checkAndRequestDriveRestore(silentIfNotFound = false) },
                                        onConfirmDriveRestore = viewModel::confirmDriveRestore,
                                        onDismissDriveDialogs = viewModel::dismissDriveDialogs,
                                        onSignOutGoogleDrive = viewModel::signOutGoogleDrive,
                                        onConfirmJsonRestore = viewModel::confirmLocalJsonRestore,
                                        onDismissJsonRestore = viewModel::dismissLocalJsonRestore
                                    )
                                    AppDestination.ABOUT -> AboutScreen()
                                }
                            }
                        }
                    }

                    if (showHistoryPinDialog) {
                        PinVerificationDialog(
                            title = "Accès à l'Historique",
                            subtitle = "Saisis ton code PIN à 4 caractères pour accéder à l'historique.",
                            onDismiss = { showHistoryPinDialog = false },
                            onVerifyPin = { pin -> viewModel.unlockHistory(pin) },
                            onSuccess = { showHistoryPinDialog = false }
                        )
                    }

                    pendingDeleteTarget?.let { target ->
                        SecureCascadeDeleteFlow(
                            target = target,
                            onVerifyPin = viewModel::verifyPin,
                            onDismiss = { pendingDeleteTarget = null },
                            onFinalConfirmDelete = {
                                viewModel.confirmDeleteTarget(target)
                                pendingDeleteTarget = null
                            }
                        )
                    }
                }
            }
        }
    }
}
