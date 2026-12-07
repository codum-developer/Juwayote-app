package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.CurrencyCode
import com.example.ui.JuwayoteUiState
import com.example.ui.theme.JuwayotePalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: JuwayoteUiState,
    onAddExpense: (Double, CurrencyCode, Long, Long, Long, String) -> Unit,
    onQuickAddEntity: (String) -> Unit,
    onQuickAddProduct: (String) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var currency by remember(state.settings.defaultCurrency) { mutableStateOf(state.settings.defaultCurrency) }
    var selectedEntityId by remember(state.entities) { mutableStateOf(state.entities.firstOrNull()?.id) }
    var selectedProductId by remember(state.products) { mutableStateOf(state.products.firstOrNull()?.id) }
    var expenseTimestamp by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var noteText by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    var newEntityName by remember { mutableStateOf("") }
    var newProductName by remember { mutableStateOf("") }
    var showAddEntityDialog by remember { mutableStateOf(false) }
    var showAddProductDialog by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val df = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE)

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
                "Karibu • RDC",
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Nouvelle sortie d'argent",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it; formError = null },
                        label = { Text("Montant sorti (${currency.symbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_amount_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CurrencyCode.entries.forEach { code ->
                            FilterChip(
                                selected = currency == code,
                                onClick = { currency = code },
                                label = { Text(code.symbol, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.testTag("expense_currency_${code.name.lowercase()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Qui a pris / dépensé ?", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                        TextButton(
                            onClick = { showAddEntityDialog = true },
                            modifier = Modifier.testTag("quick_add_entity_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Ajouter")
                        }
                    }
                    if (state.entities.isEmpty()) {
                        Text(
                            "Ajoute d'abord une entité (personne ou bénéficiaire).",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.entities.forEach { ent ->
                                FilterChip(
                                    selected = selectedEntityId == ent.id,
                                    onClick = { selectedEntityId = ent.id },
                                    label = { Text(ent.name) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Produit ou motif (pourquoi ?)", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                        TextButton(
                            onClick = { showAddProductDialog = true },
                            modifier = Modifier.testTag("quick_add_product_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Ajouter")
                        }
                    }
                    if (state.products.isEmpty()) {
                        Text(
                            "Ajoute d'abord un produit ou motif.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.products.forEach { prod ->
                                FilterChip(
                                    selected = selectedProductId == prod.id,
                                    onClick = { selectedProductId = prod.id },
                                    label = { Text(prod.name) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Date : ${df.format(Date(expenseTimestamp))}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier.testTag("expense_date_button")
                        ) {
                            Icon(Icons.Rounded.CalendarToday, contentDescription = "Changer la date", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Date")
                        }
                    }

                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Note optionnelle") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_note_input")
                    )

                    formError?.let {
                        Text(it, color = JuwayotePalette.Danger, fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_expense_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = JuwayotePalette.Success),
                        onClick = {
                            val amount = amountText.replace(",", ".").toDoubleOrNull()
                            val eId = selectedEntityId
                            val pId = selectedProductId
                            when {
                                amount == null || amount <= 0 -> formError = "Entre un montant supérieur à 0."
                                eId == null -> formError = "Sélectionne une entité."
                                pId == null -> formError = "Sélectionne un produit ou motif."
                                else -> {
                                    onAddExpense(amount, currency, eId, pId, expenseTimestamp, noteText)
                                    amountText = ""
                                    noteText = ""
                                    expenseTimestamp = System.currentTimeMillis()
                                    formError = null
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Enregistrer la sortie", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showAddEntityDialog) {
        AlertDialog(
            onDismissRequest = { showAddEntityDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Nouvelle entité", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                OutlinedTextField(
                    value = newEntityName,
                    onValueChange = { newEntityName = it },
                    label = { Text("Nom de la personne / entité") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newEntityName.isNotBlank()) {
                        onQuickAddEntity(newEntityName)
                        newEntityName = ""
                    }
                    showAddEntityDialog = false
                }) { Text("Ajouter") }
            },
            dismissButton = {
                TextButton(onClick = { showAddEntityDialog = false }) { Text("Annuler") }
            }
        )
    }

    if (showAddProductDialog) {
        AlertDialog(
            onDismissRequest = { showAddProductDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Nouveau produit / motif", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                OutlinedTextField(
                    value = newProductName,
                    onValueChange = { newProductName = it },
                    label = { Text("Nom du produit ou motif") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newProductName.isNotBlank()) {
                        onQuickAddProduct(newProductName)
                        newProductName = ""
                    }
                    showAddProductDialog = false
                }) { Text("Ajouter") }
            },
            dismissButton = {
                TextButton(onClick = { showAddProductDialog = false }) { Text("Annuler") }
            }
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = expenseTimestamp)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { picked ->
                        val nowCal = Calendar.getInstance()
                        val pickedCal = Calendar.getInstance().apply { timeInMillis = picked }
                        pickedCal.set(Calendar.HOUR_OF_DAY, nowCal.get(Calendar.HOUR_OF_DAY))
                        pickedCal.set(Calendar.MINUTE, nowCal.get(Calendar.MINUTE))
                        expenseTimestamp = pickedCal.timeInMillis
                    }
                    showDatePicker = false
                }) { Text("Valider") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Annuler") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
