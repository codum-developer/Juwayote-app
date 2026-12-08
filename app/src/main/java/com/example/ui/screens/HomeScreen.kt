package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowDropUp
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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

private data class DropdownOption(
    val id: Long,
    val label: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: JuwayoteUiState,
    onAddExpense: (Double, CurrencyCode, Long, Long, Long, String) -> Unit,
    onQuickAddEntity: (String) -> Unit,
    onQuickAddProduct: (String) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var currency by remember(state.settings.defaultCurrency) { mutableStateOf(state.settings.defaultCurrency) }

    var selectedEntityId by remember { mutableStateOf<Long?>(state.entities.firstOrNull()?.id) }
    var entityText by remember { mutableStateOf(state.entities.firstOrNull()?.name.orEmpty()) }
    var pendingSelectEntityName by remember { mutableStateOf<String?>(null) }

    var selectedProductId by remember { mutableStateOf<Long?>(state.products.firstOrNull()?.id) }
    var productText by remember { mutableStateOf(state.products.firstOrNull()?.name.orEmpty()) }
    var pendingSelectProductName by remember { mutableStateOf<String?>(null) }

    var expenseTimestamp by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var noteText by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    var newEntityName by remember { mutableStateOf("") }
    var newProductName by remember { mutableStateOf("") }
    var showAddEntityDialog by remember { mutableStateOf(false) }
    var showAddProductDialog by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    // Synchronisation automatique lorsque la liste d'entités est chargée ou enrichie
    LaunchedEffect(state.entities) {
        val pendingName = pendingSelectEntityName
        if (pendingName != null) {
            val created = state.entities.firstOrNull { it.name.equals(pendingName.trim(), ignoreCase = true) }
            if (created != null) {
                selectedEntityId = created.id
                entityText = created.name
                pendingSelectEntityName = null
                return@LaunchedEffect
            }
        }
        val current = state.entities.firstOrNull { it.id == selectedEntityId }
        if (current != null) {
            if (entityText.isBlank()) entityText = current.name
        } else {
            val first = state.entities.firstOrNull()
            selectedEntityId = first?.id
            entityText = first?.name.orEmpty()
        }
    }

    // Synchronisation automatique lorsque la liste de produits/motifs est chargée ou enrichie
    LaunchedEffect(state.products) {
        val pendingName = pendingSelectProductName
        if (pendingName != null) {
            val created = state.products.firstOrNull { it.name.equals(pendingName.trim(), ignoreCase = true) }
            if (created != null) {
                selectedProductId = created.id
                productText = created.name
                pendingSelectProductName = null
                return@LaunchedEffect
            }
        }
        val current = state.products.firstOrNull { it.id == selectedProductId }
        if (current != null) {
            if (productText.isBlank()) productText = current.name
        } else {
            val first = state.products.firstOrNull()
            selectedProductId = first?.id
            productText = first?.name.orEmpty()
        }
    }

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

                    // Sélecteur Entité : bouton "Ajouter" au-dessus + champ de saisie avec bouton liste déroulante à droite
                    SelectableDropdownField(
                        sectionTitle = "Qui a pris / dépensé ?",
                        fieldLabel = "Entité (personne ou bénéficiaire)",
                        emptyHint = "Ajoute d'abord une entité via le bouton Ajouter ci-dessus.",
                        value = entityText,
                        selectedId = selectedEntityId,
                        options = state.entities.map { DropdownOption(it.id, it.name) },
                        onValueChange = { text ->
                            entityText = text
                            selectedEntityId = state.entities.firstOrNull {
                                it.name.equals(text.trim(), ignoreCase = true)
                            }?.id
                            formError = null
                        },
                        onSelectOption = { option ->
                            selectedEntityId = option.id
                            entityText = option.label
                            formError = null
                        },
                        onClickAdd = {
                            newEntityName = if (selectedEntityId == null && entityText.isNotBlank()) entityText.trim() else ""
                            showAddEntityDialog = true
                        },
                        addButtonTag = "quick_add_entity_button",
                        fieldTag = "expense_entity_input",
                        dropdownButtonTag = "expense_entity_dropdown_button"
                    )

                    // Sélecteur Produit / Motif : bouton "Ajouter" au-dessus + champ de saisie avec bouton liste déroulante à droite
                    SelectableDropdownField(
                        sectionTitle = "Produit ou motif (pourquoi ?)",
                        fieldLabel = "Produit ou motif",
                        emptyHint = "Ajoute d'abord un produit ou motif via le bouton Ajouter ci-dessus.",
                        value = productText,
                        selectedId = selectedProductId,
                        options = state.products.map { DropdownOption(it.id, it.name) },
                        onValueChange = { text ->
                            productText = text
                            selectedProductId = state.products.firstOrNull {
                                it.name.equals(text.trim(), ignoreCase = true)
                            }?.id
                            formError = null
                        },
                        onSelectOption = { option ->
                            selectedProductId = option.id
                            productText = option.label
                            formError = null
                        },
                        onClickAdd = {
                            newProductName = if (selectedProductId == null && productText.isNotBlank()) productText.trim() else ""
                            showAddProductDialog = true
                        },
                        addButtonTag = "quick_add_product_button",
                        fieldTag = "expense_product_input",
                        dropdownButtonTag = "expense_product_dropdown_button"
                    )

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
                                ?: state.entities.firstOrNull { it.name.equals(entityText.trim(), ignoreCase = true) }?.id
                            val pId = selectedProductId
                                ?: state.products.firstOrNull { it.name.equals(productText.trim(), ignoreCase = true) }?.id
                            when {
                                amount == null || amount <= 0 -> formError = "Entre un montant supérieur à 0."
                                eId == null -> formError = if (entityText.isBlank()) {
                                    "Sélectionne une entité dans la liste."
                                } else {
                                    "Entité introuvable. Choisis dans la liste ou appuie sur « Ajouter »."
                                }
                                pId == null -> formError = if (productText.isBlank()) {
                                    "Sélectionne un produit ou motif dans la liste."
                                } else {
                                    "Produit introuvable. Choisis dans la liste ou appuie sur « Ajouter »."
                                }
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
                    val trimmed = newEntityName.trim()
                    if (trimmed.isNotBlank()) {
                        pendingSelectEntityName = trimmed
                        onQuickAddEntity(trimmed)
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
                    val trimmed = newProductName.trim()
                    if (trimmed.isNotBlank()) {
                        pendingSelectProductName = trimmed
                        onQuickAddProduct(trimmed)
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

/**
 * Champ de saisie doté d'un bouton "Ajouter" au-dessus et d'un bouton à droite
 * ouvrant la liste déroulante complète des entités ou produits déjà configurés.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectableDropdownField(
    sectionTitle: String,
    fieldLabel: String,
    emptyHint: String,
    value: String,
    selectedId: Long?,
    options: List<DropdownOption>,
    onValueChange: (String) -> Unit,
    onSelectOption: (DropdownOption) -> Unit,
    onClickAdd: () -> Unit,
    addButtonTag: String,
    fieldTag: String,
    dropdownButtonTag: String
) {
    var expanded by remember { mutableStateOf(false) }
    var filterByQuery by remember { mutableStateOf(false) }

    val displayedOptions = remember(options, value, filterByQuery) {
        if (!filterByQuery || value.isBlank()) {
            options
        } else {
            options.filter { it.label.contains(value.trim(), ignoreCase = true) }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                sectionTitle,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onClickAdd,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(addButtonTag)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Ajouter")
            }
        }

        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { isExpanding ->
                if (!isExpanding) expanded = false
            }
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = { newText ->
                    filterByQuery = true
                    onValueChange(newText)
                    expanded = options.any { it.label.contains(newText.trim(), ignoreCase = true) }
                },
                label = { Text(fieldLabel) },
                placeholder = {
                    Text(if (options.isEmpty()) emptyHint else "Saisir ou ouvrir la liste")
                },
                singleLine = true,
                trailingIcon = {
                    IconButton(
                        onClick = {
                            filterByQuery = false
                            expanded = !expanded
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag(dropdownButtonTag)
                    ) {
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.ArrowDropUp else Icons.Rounded.ArrowDropDown,
                            contentDescription = "Ouvrir la liste déroulante"
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryEditable, enabled = true)
                    .testTag(fieldTag)
            )

            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                if (displayedOptions.isEmpty()) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (options.isEmpty()) "Aucun élément défini. Utilise « Ajouter »."
                                else "Aucun résultat pour « $value ».",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = { expanded = false }
                    )
                } else {
                    displayedOptions.forEach { option ->
                        val isSelected = option.id == selectedId
                        DropdownMenuItem(
                            text = {
                                Text(
                                    option.label,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            trailingIcon = if (isSelected) {
                                {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            } else null,
                            onClick = {
                                filterByQuery = false
                                onSelectOption(option)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}
