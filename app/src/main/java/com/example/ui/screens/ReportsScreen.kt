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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.JuwayoteUiState
import com.example.ui.components.DailyComparisonChart
import com.example.ui.theme.JuwayotePalette
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    state: JuwayoteUiState,
    onSelectPeriod: (Long, Long, String) -> Unit,
    onSharePdf: () -> Unit,
    onPrintPdf: () -> Unit
) {
    val nf = NumberFormat.getNumberInstance(Locale.FRANCE)
    var showDateRangePicker by remember { mutableStateOf(false) }
    val report = state.reportData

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Rapports & Classements",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.selectedPeriodLabel == "Mois en cours",
                    onClick = {
                        onSelectPeriod(
                            JuwayoteUiState.defaultMonthStart(),
                            JuwayoteUiState.defaultMonthEnd(),
                            "Mois en cours"
                        )
                    },
                    label = { Text("Mois en cours") },
                    modifier = Modifier.testTag("report_period_current_month")
                )
                FilterChip(
                    selected = state.selectedPeriodLabel == "Mois précédent",
                    onClick = {
                        val cal = Calendar.getInstance().apply { add(Calendar.MONTH, -1) }
                        cal.set(Calendar.DAY_OF_MONTH, 1)
                        cal.set(Calendar.HOUR_OF_DAY, 0)
                        cal.set(Calendar.MINUTE, 0)
                        cal.set(Calendar.SECOND, 0)
                        cal.set(Calendar.MILLISECOND, 0)
                        val start = cal.timeInMillis
                        cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                        cal.set(Calendar.HOUR_OF_DAY, 23)
                        cal.set(Calendar.MINUTE, 59)
                        cal.set(Calendar.SECOND, 59)
                        cal.set(Calendar.MILLISECOND, 999)
                        onSelectPeriod(start, cal.timeInMillis, "Mois précédent")
                    },
                    label = { Text("Mois précédent") },
                    modifier = Modifier.testTag("report_period_previous_month")
                )
                OutlinedButton(
                    onClick = { showDateRangePicker = true },
                    modifier = Modifier.testTag("report_period_custom_button")
                ) {
                    Text("Période")
                }
            }

            if (report != null) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Totaux (${state.selectedPeriodLabel})",
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Total Franc congolais : ${nf.format(report.totalCdf)} FC",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Total Dollar américain : ${nf.format(report.totalUsd)} USD",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Total consolidé (FC + USD converti) : ${nf.format(report.consolidatedTotalCdf)} FC",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.5.sp
                        )
                    }
                }

                DailyComparisonChart(
                    dailyTotals = report.dailyTotals,
                    recordDay = report.recordDay
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("report_share_pdf_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        onClick = onSharePdf
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("PDF / Partager")
                    }
                    OutlinedButton(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("report_print_pdf_button"),
                        onClick = onPrintPdf
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Imprimer")
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Classement par entités", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        if (report.entityRankings.isEmpty()) {
                            Text("Aucune donnée sur cette période.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            report.entityRankings.forEachIndexed { idx, row ->
                                Text(
                                    "${idx + 1}. ${row.name} — ${nf.format(row.totalCdf)} FC + ${nf.format(row.totalUsd)} USD (≈ ${nf.format(row.consolidatedInCdf)} FC)",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Classement par produits / motifs", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        if (report.productRankings.isEmpty()) {
                            Text("Aucune donnée sur cette période.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            report.productRankings.forEachIndexed { idx, row ->
                                Text(
                                    "${idx + 1}. ${row.name} (${row.count}x) — ${nf.format(row.totalCdf)} FC + ${nf.format(row.totalUsd)} USD",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDateRangePicker) {
        val rangeState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDateRangePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val start = rangeState.selectedStartDateMillis
                    val end = rangeState.selectedEndDateMillis
                    if (start != null && end != null) {
                        onSelectPeriod(start, end + 86_399_999L, "Période personnalisée")
                    }
                    showDateRangePicker = false
                }) { Text("Appliquer") }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) { Text("Annuler") }
            }
        ) {
            DateRangePicker(state = rangeState)
        }
    }
}
