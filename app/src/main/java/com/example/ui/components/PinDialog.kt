package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ui.DeleteTargetType
import com.example.ui.PendingDeleteTarget
import com.example.ui.theme.JuwayotePalette

@Composable
fun PinVerificationDialog(
    title: String,
    subtitle: String,
    warningBanner: String? = null,
    onDismiss: () -> Unit,
    onVerifyPin: (String) -> Boolean,
    onSuccess: () -> Unit
) {
    var pinInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        icon = {
            Icon(
                imageVector = if (warningBanner != null) Icons.Rounded.Warning else Icons.Rounded.Lock,
                contentDescription = null,
                tint = if (warningBanner != null) JuwayotePalette.Danger else MaterialTheme.colorScheme.secondary
            )
        },
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle)
                if (warningBanner != null) {
                    Surface(
                        color = JuwayotePalette.Danger.copy(alpha = 0.24f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = warningBanner,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 4) pinInput = it },
                    label = { Text("Code PIN (4 caractères)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pin_dialog_input")
                )
                errorMsg?.let {
                    Text(it, color = JuwayotePalette.Danger, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            Button(
                modifier = Modifier.testTag("pin_dialog_confirm_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (warningBanner != null) JuwayotePalette.Danger else MaterialTheme.colorScheme.primary
                ),
                onClick = {
                    if (pinInput.length != 4) {
                        errorMsg = "Entre exactement 4 caractères."
                    } else if (onVerifyPin(pinInput)) {
                        onSuccess()
                    } else {
                        errorMsg = "Code PIN incorrect."
                    }
                }
            ) {
                Text("Valider")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

/**
 * Flux sécurisé en deux étapes pour supprimer une entité ou un produit :
 * 1) Demande le code PIN à 4 caractères avec avertissement explicite de suppression en cascade ;
 * 2) Exige une confirmation finale explicite avant d'effacer définitivement.
 */
@Composable
fun SecureCascadeDeleteFlow(
    target: PendingDeleteTarget,
    onVerifyPin: (String) -> Boolean,
    onDismiss: () -> Unit,
    onFinalConfirmDelete: () -> Unit
) {
    var pinVerified by remember { mutableStateOf(false) }

    val cascadeWarning = when (target.type) {
        DeleteTargetType.EXPENSE -> null
        DeleteTargetType.ENTITY ->
            "ATTENTION : La suppression de l'entité « ${target.label} » supprimera également toutes les données qui lui sont associées (${target.linkedExpensesCount} dépense(s))."
        DeleteTargetType.PRODUCT ->
            "ATTENTION : La suppression du produit/motif « ${target.label} » supprimera également toutes les données qui lui sont associées (${target.linkedExpensesCount} dépense(s))."
    }

    if (!pinVerified) {
        PinVerificationDialog(
            title = "Code PIN requis",
            subtitle = "Saisis ton code PIN à 4 caractères pour autoriser la suppression de « ${target.label} ».",
            warningBanner = cascadeWarning,
            onDismiss = onDismiss,
            onVerifyPin = onVerifyPin,
            onSuccess = {
                if (target.type == DeleteTargetType.EXPENSE) {
                    onFinalConfirmDelete()
                } else {
                    pinVerified = true
                }
            }
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = JuwayotePalette.Danger)
                    Spacer(Modifier.width(8.dp))
                    Text("Confirmation finale", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Text(
                    "Confirmes-tu définitivement la suppression de « ${target.label} » et des ${target.linkedExpensesCount} dépense(s) associée(s) ? Cette opération est irréversible.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    modifier = Modifier.testTag("cascade_delete_final_confirm_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = JuwayotePalette.Danger),
                    onClick = onFinalConfirmDelete
                ) {
                    Text("Oui, tout supprimer")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Annuler", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

/**
 * Réinitialisation encadrée du code PIN (avec avertissement explicite et double saisie).
 */
@Composable
fun ControlledPinResetDialog(
    onDismiss: () -> Unit,
    onConfirmReset: (String) -> Boolean
) {
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var acknowledged by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(Icons.Rounded.LockReset, contentDescription = null, tint = JuwayotePalette.AccentGold)
        },
        title = {
            Text("Réinitialisation encadrée du PIN", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Cette action remplace immédiatement ton ancien code PIN à 4 caractères sur cet appareil sans effacer tes dépenses.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 4) newPin = it },
                    label = { Text("Nouveau code PIN (4 caractères)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 4) confirmPin = it },
                    label = { Text("Confirmer le nouveau PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(
                        checked = acknowledged,
                        onCheckedChange = { acknowledged = it }
                    )
                    Text(
                        "Je confirme vouloir réinitialiser mon PIN.",
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                errorMsg?.let { Text(it, color = JuwayotePalette.Danger, fontWeight = FontWeight.SemiBold) }
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = JuwayotePalette.AccentGold),
                onClick = {
                    when {
                        !acknowledged -> errorMsg = "Coche la confirmation encadrée."
                        newPin.length != 4 -> errorMsg = "Le code PIN doit contenir exactement 4 caractères."
                        newPin != confirmPin -> errorMsg = "Les deux codes PIN ne correspondent pas."
                        onConfirmReset(newPin) -> onDismiss()
                        else -> errorMsg = "Impossible de réinitialiser le PIN."
                    }
                }
            ) {
                Text("Réinitialiser")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
