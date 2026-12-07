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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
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
    onStartGoogleSignIn: () -> Unit,
    onUploadFirebaseBackup: () -> Unit,
    onRequestCloudRestore: () -> Unit,
    onConfirmCloudRestore: (RestoreMode) -> Unit,
    onDismissCloudDialogs: () -> Unit,
    onSignOutFirebase: () -> Unit,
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
                    "Rappel important : avant toute mise à jour de l'APK, exporte une sauvegarde JSON locale et conserve la même clé de signature pour éviter toute perte de données.",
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

            // Intégration Firebase "Juwayote"
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Sauvegarde Cloud Firebase (Juwayote)", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)

                    val account = state.firebaseAccount
                    if (account == null) {
                        Text(
                            "Connecte ton compte Google pour sauvegarder et restaurer tes données sur Firebase.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                        Button(
                            onClick = onStartGoogleSignIn,
                            enabled = !state.isCloudBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("firebase_google_signin_button")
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
                        // Une fois le compte connecté : carte compte SANS mot de passe + bouton Restaurer les données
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
                                Text(account.displayName, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                                Text(account.email, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                                Text(
                                    "Compte Firebase vérifié • ID : ${account.uid.take(10)}…",
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("firebase_upload_backup_button"),
                                enabled = !state.isCloudBusy,
                                onClick = onUploadFirebaseBackup
                            ) {
                                Text("Sauvegarder Cloud")
                            }
                            Button(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("firebase_restore_data_button"),
                                enabled = !state.isCloudBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                onClick = onRequestCloudRestore
                            ) {
                                Text(
                                    "Restaurer les données",
                                    color = MaterialTheme.colorScheme.onSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        TextButton(
                            onClick = onSignOutFirebase,
                            modifier = Modifier.testTag("firebase_signout_button")
                        ) {
                            Text("Déconnecter le compte", color = JuwayotePalette.Danger)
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

    if (state.cloudRestoreBlockedAlreadySynced) {
        AlertDialog(
            onDismissRequest = onDismissCloudDialogs,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Données déjà présentes localement", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Text(
                    "Les données de votre sauvegarde Cloud sont déjà disponibles et identiques sur cet appareil. Aucune restauration n'est nécessaire.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(onClick = onDismissCloudDialogs) { Text("OK (Sawa)") }
            }
        )
    }

    state.pendingCloudRestore?.let { summary ->
        AlertDialog(
            onDismissRequest = onDismissCloudDialogs,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Restaurer depuis Firebase", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold) },
            text = {
                val warn = if (state.cloudRestoreNeedsOverwriteConfirm) {
                    "\n\nATTENTION : Des données locales existent déjà sur cet appareil. Confirme si tu veux Fusionner ou Remplacer."
                } else ""
                Text(
                    "Sauvegarde Cloud détectée : ${summary.expenseCount} dépense(s) (${nf.format(summary.totalCdf)} FC + ${nf.format(summary.totalUsd)} USD).$warn",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onConfirmCloudRestore(RestoreMode.MERGE) }) { Text("Fusionner") }
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = JuwayotePalette.Danger),
                        onClick = { onConfirmCloudRestore(RestoreMode.REPLACE) }
                    ) { Text("Remplacer") }
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissCloudDialogs) { Text("Annuler") }
            }
        )
    }
}
