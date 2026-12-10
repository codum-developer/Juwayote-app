package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.backup.RestoreMode
import com.example.data.local.CurrencyCode
import com.example.data.local.PersonEntity
import com.example.data.local.ProductEntity
import com.example.ui.JuwayoteUiState
import com.example.ui.components.ControlledPinResetDialog
import com.example.ui.theme.JuwayotePalette
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    state: JuwayoteUiState,
    onSaveSettings: (CurrencyCode, Double, Boolean, Boolean) -> Unit,
    onChangePin: (String, String) -> Boolean,
    onResetPinControlled: (String) -> Boolean,
    onRequestDeleteEntity: (PersonEntity) -> Unit,
    onRequestDeleteProduct: (ProductEntity) -> Unit,
    onExportJsonSaf: () -> Unit,
    onShareJsonFallback: () -> Unit,
    onImportJsonSaf: () -> Unit,
    onStartGoogleDriveSignIn: () -> Unit,
    onToggleAutoDriveBackup: (Boolean) -> Unit,
    onBackupToDriveNow: () -> Unit,
    onForceOverwriteDriveBackup: () -> Unit,
    onRequestDriveRestore: () -> Unit,
    onConfirmDriveRestore: (RestoreMode) -> Unit,
    onDismissDriveDialogs: () -> Unit,
    onSignOutGoogleDrive: () -> Unit,
    onConfirmJsonRestore: (RestoreMode) -> Unit,
    onDismissJsonRestore: () -> Unit
) {
    var selectedCurrency by remember(state.settings.defaultCurrency) { mutableStateOf(state.settings.defaultCurrency) }
    var rateText by remember(state.settings.usdToCdfRate) { mutableStateOf(state.settings.usdToCdfRate.toString()) }
    var dailyNotif by remember(state.settings.dailyReportReminderEnabled) { mutableStateOf(state.settings.dailyReportReminderEnabled) }
    var morning7am by remember(state.settings.morning7amTopSpenderEnabled) { mutableStateOf(state.settings.morning7amTopSpenderEnabled) }

    var oldPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var showControlledResetDialog by remember { mutableStateOf(false) }

    val nf = NumberFormat.getNumberInstance(Locale.FRANCE)
    val df = SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE)
    val dateTimeFmt = SimpleDateFormat("dd/MM/yyyy 'à' HH:mm", Locale.FRANCE)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(JuwayotePalette.BgPage),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "Paramètres & Sauvegardes",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            // Rappel sauvegarde locale avant mise à jour
            Card(colors = CardDefaults.cardColors(containerColor = JuwayotePalette.AccentGold.copy(alpha = 0.28f))) {
                Text(
                    "Rappel important : avant toute mise à jour de l'APK, exporte une sauvegarde JSON locale ou lance une sauvegarde Google Drive pour éviter toute perte de données.",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 12.5.sp,
                    modifier = Modifier.padding(12.dp)
                )
            }

            // Devise, taux & notifications
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Devise, taux & notifications locales", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CurrencyCode.entries.forEach { code ->
                            FilterChip(
                                selected = selectedCurrency == code,
                                onClick = { selectedCurrency = code },
                                label = { Text(code.symbol) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text("Taux de référence (1 USD en FC)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rappel quotidien de rapport", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Switch(checked = dailyNotif, onCheckedChange = { dailyNotif = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Bilan 07h00 (top dépensier d'hier)", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Switch(checked = morning7am, onCheckedChange = { morning7am = it })
                    }
                    Button(
                        onClick = {
                            val r = rateText.replace(",", ".").toDoubleOrNull() ?: state.settings.usdToCdfRate
                            onSaveSettings(selectedCurrency, r, dailyNotif, morning7am)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_save_preferences_button")
                    ) {
                        Text("Enregistrer les préférences")
                    }
                }
            }

            // Sauvegarde / Restauration JSON Locale
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Sauvegarde & Restauration JSON locale", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_json_button"),
                            onClick = onExportJsonSaf
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Exporter JSON")
                        }
                        OutlinedButton(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_json_button"),
                            onClick = onImportJsonSaf
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Importer JSON")
                        }
                    }
                    OutlinedButton(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("share_json_fallback_button"),
                        onClick = onShareJsonFallback
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Partager la sauvegarde JSON (secours)")
                    }
                }
            }

            // Sauvegarde Google Drive isolée (appDataFolder)
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Sauvegarde Google Drive (Espace privé)",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (state.driveAccount != null && !state.driveNeedsReauth) {
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ) {
                            Text(
                                text = when {
                                    state.driveAccount == null -> "Hors ligne"
                                    state.driveNeedsReauth -> "À reconnecter"
                                    else -> "appDataFolder"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (state.driveNeedsReauth) JuwayotePalette.Danger else MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    val account = state.driveAccount
                    if (account == null) {
                        Text(
                            "Connecte ton compte Google pour sauvegarder automatiquement tes données dans le dossier caché et protégé de l'application sur Google Drive (non modifiable manuellement dans Mon Drive).",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                        Button(
                            onClick = onStartGoogleDriveSignIn,
                            enabled = !state.isCloudBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("drive_google_signin_button")
                        ) {
                            if (state.isCloudBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Rounded.CloudQueue, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Se connecter avec Google")
                            }
                        }
                    } else {
                        // Carte compte connecté (sans mot de passe) + état + date de dernière sauvegarde
                        Surface(
                            color = JuwayotePalette.PrimaryDark.copy(alpha = 0.55f),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (state.driveNeedsReauth) Icons.Rounded.WarningAmber else Icons.Rounded.CloudDone,
                                        contentDescription = null,
                                        tint = if (state.driveNeedsReauth) JuwayotePalette.Danger else MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(account.displayName, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                                }
                                Text(account.email, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                                Text(
                                    text = "État : ${state.driveStatusLabel}",
                                    color = if (state.driveNeedsReauth) JuwayotePalette.Danger else MaterialTheme.colorScheme.secondary,
                                    fontSize = 12.sp
                                )
                                val lastSyncText = if (state.settings.lastDriveBackupAt > 0L) {
                                    "Dernière sauvegarde Drive : ${dateTimeFmt.format(Date(state.settings.lastDriveBackupAt))}"
                                } else {
                                    "Aucune sauvegarde Drive effectuée sur cet appareil."
                                }
                                Text(
                                    text = lastSyncText,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.5.sp
                                )
                            }
                        }

                        if (state.driveNeedsReauth) {
                            Button(
                                onClick = onStartGoogleDriveSignIn,
                                enabled = !state.isCloudBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = JuwayotePalette.Danger),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("drive_reauth_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Se reconnecter à Google Drive")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Sauvegarde automatique",
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "Envoie discrètement après chaque modification (délai anti-rebond) et à la fermeture.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.5.sp
                                )
                            }
                            Switch(
                                checked = state.settings.autoDriveBackupEnabled,
                                onCheckedChange = onToggleAutoDriveBackup,
                                modifier = Modifier.testTag("drive_auto_backup_switch")
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("drive_upload_backup_button"),
                                enabled = !state.isCloudBusy,
                                onClick = onBackupToDriveNow
                            ) {
                                if (state.isCloudBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Sauvegarder")
                                }
                            }
                            Button(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("drive_restore_data_button"),
                                enabled = !state.isCloudBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                onClick = onRequestDriveRestore
                            ) {
                                Text(
                                    "Restaurer",
                                    color = MaterialTheme.colorScheme.onSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        TextButton(
                            onClick = onSignOutGoogleDrive,
                            modifier = Modifier.testTag("drive_signout_button")
                        ) {
                            Text("Déconnecter le compte Google", color = JuwayotePalette.Danger)
                        }
                    }
                }
            }

            // Gestion du PIN (modification + réinitialisation encadrée)
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sécurité Code PIN (4 caractères)", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = oldPin,
                        onValueChange = { if (it.length <= 4) oldPin = it },
                        label = { Text("Ancien PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 4) newPin = it },
                        label = { Text("Nouveau PIN (4 caractères)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("change_pin_button"),
                            onClick = {
                                if (onChangePin(oldPin, newPin)) {
                                    oldPin = ""
                                    newPin = ""
                                }
                            }
                        ) { Text("Modifier le PIN") }
                        OutlinedButton(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("controlled_reset_pin_button"),
                            onClick = { showControlledResetDialog = true }
                        ) { Text("Réinitialiser PIN") }
                    }
                }
            }

            // Suppression sécurisée Entités & Produits
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Entités enregistrées (PIN requis pour supprimer)", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    state.entities.forEach { ent ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(ent.name, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            IconButton(
                                onClick = { onRequestDeleteEntity(ent) },
                                modifier = Modifier.testTag("delete_entity_button_${ent.id}")
                            ) {
                                Icon(Icons.Rounded.DeleteForever, contentDescription = "Supprimer ${ent.name}", tint = JuwayotePalette.Danger)
                            }
                        }
                    }
                    HorizontalDivider()
                    Text("Produits / Motifs enregistrés (PIN requis)", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    state.products.forEach { prod ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(prod.name, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            IconButton(
                                onClick = { onRequestDeleteProduct(prod) },
                                modifier = Modifier.testTag("delete_product_button_${prod.id}")
                            ) {
                                Icon(Icons.Rounded.DeleteForever, contentDescription = "Supprimer ${prod.name}", tint = JuwayotePalette.Danger)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showControlledResetDialog) {
        ControlledPinResetDialog(
            onDismiss = { showControlledResetDialog = false },
            onConfirmReset = onResetPinControlled
        )
    }

    state.pendingJsonRestore?.let { summary ->
        val periodStr = if (summary.minTimestamp != null && summary.maxTimestamp != null) {
            "Du ${df.format(Date(summary.minTimestamp))} au ${df.format(Date(summary.maxTimestamp))}"
        } else {
            "Aucune date d'entrée"
        }
        AlertDialog(
            onDismissRequest = onDismissJsonRestore,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Restaurer la sauvegarde JSON", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Résumé du fichier :\n" +
                        "• ${summary.expenseCount} entrée(s) ($periodStr)\n" +
                        "• ${summary.entityCount} entité(s) • ${summary.productCount} produit(s)\n" +
                        "• Totaux : ${nf.format(summary.totalCdf)} FC et ${nf.format(summary.totalUsd)} USD\n\n" +
                        "Souhaites-tu Fusionner ou Remplacer les données locales ?",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onConfirmJsonRestore(RestoreMode.MERGE) }) { Text("Fusionner") }
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = JuwayotePalette.Danger),
                        onClick = { onConfirmJsonRestore(RestoreMode.REPLACE) }
                    ) { Text("Remplacer") }
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissJsonRestore) { Text("Annuler") }
            }
        )
    }

    if (state.driveRestoreBlockedAlreadySynced) {
        AlertDialog(
            onDismissRequest = onDismissDriveDialogs,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Données déjà à jour", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Text(
                    "Les données de votre sauvegarde Google Drive (appDataFolder) sont déjà identiques à celles présentes sur cet appareil.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(onClick = onDismissDriveDialogs) { Text("OK (Sawa)") }
            }
        )
    }

    state.pendingDriveRestore?.let { preview ->
        val summary = preview.summary
        val backupDate = dateTimeFmt.format(Date(summary.payload.updatedAt))
        val deviceLabel = summary.payload.deviceName.ifBlank { "Appareil précédent" }
        val warn = if (state.driveRestoreNeedsOverwriteConfirm) {
            "\n\nATTENTION : Des données locales existent déjà sur cet appareil. Choisis « Fusionner » pour conserver les deux ou « Remplacer » pour écraser les données locales."
        } else {
            ""
        }
        AlertDialog(
            onDismissRequest = onDismissDriveDialogs,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Restaurer depuis Google Drive", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Sauvegarde trouvée dans appDataFolder :\n" +
                        "• Date : $backupDate\n" +
                        "• Appareil : $deviceLabel (schéma v${summary.payload.schemaVersion})\n" +
                        "• Contenu : ${summary.expenseCount} dépense(s), ${summary.entityCount} entité(s), ${summary.productCount} motif(s)\n" +
                        "• Totaux : ${nf.format(summary.totalCdf)} FC + ${nf.format(summary.totalUsd)} USD" +
                        warn,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onConfirmDriveRestore(RestoreMode.MERGE) }) { Text("Fusionner") }
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = JuwayotePalette.Danger),
                        onClick = { onConfirmDriveRestore(RestoreMode.REPLACE) }
                    ) { Text("Remplacer") }
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDriveDialogs) { Text("Annuler") }
            }
        )
    }

    state.pendingDriveConflict?.let { conflict ->
        val summary = conflict.summary
        val backupDate = dateTimeFmt.format(Date(summary.payload.updatedAt))
        val deviceLabel = summary.payload.deviceName.ifBlank { "un autre appareil" }
        AlertDialog(
            onDismissRequest = onDismissDriveDialogs,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Conflit multi-appareils détecté", color = JuwayotePalette.Danger, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Une sauvegarde plus récente provenant de $deviceLabel ($backupDate) est déjà présente sur Google Drive :\n" +
                        "• ${summary.expenseCount} dépense(s) • ${nf.format(summary.totalCdf)} FC + ${nf.format(summary.totalUsd)} USD\n\n" +
                        "Pour éviter d'écraser ces données par erreur, que veux-tu faire ?",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onConfirmDriveRestore(RestoreMode.MERGE) }
                    ) {
                        Text("Fusionner Drive avec cet appareil")
                    }
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            onDismissDriveDialogs()
                            onForceOverwriteDriveBackup()
                        }
                    ) {
                        Text("Écraser Drive avec cet appareil", color = JuwayotePalette.Danger)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDriveDialogs) { Text("Plus tard") }
            }
        )
    }
}
