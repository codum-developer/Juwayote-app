package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.RankingRow
import com.example.ui.JuwayoteUiState
import com.example.ui.RankingCategory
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
    onOpenRankingDetail: (RankingCategory, Int, RankingRow) -> Unit,
    onCloseRankingDetail: () -> Unit,
    onSharePdf: () -> Unit,
    onPrintPdf: () -> Unit
) {
    AnimatedContent(
        targetState = state.rankingDetail,
        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
        label = "reportsDetailTransition"
    ) { activeDetail ->
        if (activeDetail != null) {
            RankingDetailScreen(
                detail = activeDetail,
                onBack = onCloseRankingDetail
            )
        } else {
            ReportsOverviewContent(
                state = state,
                onSelectPeriod = onSelectPeriod,
                onOpenRankingDetail = onOpenRankingDetail,
                onSharePdf = onSharePdf,
                onPrintPdf = onPrintPdf
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportsOverviewContent(
    state: JuwayoteUiState,
    onSelectPeriod: (Long, Long, String) -> Unit,
    onOpenRankingDetail: (RankingCategory, Int, RankingRow) -> Unit,
    onSharePdf: () -> Unit,
    onPrintPdf: () -> Unit
) {
    val nf = remember {
        NumberFormat.getNumberInstance(Locale.FRANCE).apply {
            maximumFractionDigits = 2
        }
    }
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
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
                // 1. Cartes récapitulatives côte à côte de hauteur et largeur identiques
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SummaryStatCard(
                        label = "Dépenses en Franc congolais",
                        valueText = "${nf.format(report.totalCdf)} FC",
                        accentColor = JuwayotePalette.Secondary,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("report_summary_cdf_card")
                    )
                    SummaryStatCard(
                        label = "Dépenses en Dollar américain",
                        valueText = "${nf.format(report.totalUsd)} USD",
                        accentColor = JuwayotePalette.Primary,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("report_summary_usd_card")
                    )
                }

                // 2. Classement par personne / entité (cliquable pour voir le détail par motif)
                RankingSectionCard(
                    title = "Classement par personne / entité",
                    description = "Qui ou quel poste a cumulé le plus de dépenses sur la période choisie. Touche une ligne pour voir ses opérations.",
                    rows = report.entityRankings.sortedByDescending { it.consolidatedInCdf },
                    nf = nf,
                    containerTag = "report_entity_ranking_card",
                    onItemClick = { rank, row ->
                        onOpenRankingDetail(RankingCategory.ENTITY, rank, row)
                    }
                )

                // 3. Classement par motif (cliquable pour voir le détail par entité)
                RankingSectionCard(
                    title = "Classement par motif",
                    description = "Les motifs (\"pourquoi\") qui représentent le plus de sorties d'argent. Touche une ligne pour voir ses opérations.",
                    rows = report.productRankings.sortedByDescending { it.consolidatedInCdf },
                    nf = nf,
                    containerTag = "report_product_ranking_card",
                    onItemClick = { rank, row ->
                        onOpenRankingDetail(RankingCategory.PRODUCT, rank, row)
                    }
                )

                // Graphique comparatif journalier interactif avec Jour Record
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

@Composable
private fun SummaryStatCard(
    label: String,
    valueText: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, JuwayotePalette.Border.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 16.sp
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = valueText,
                color = accentColor,
                fontSize = 21.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RankingSectionCard(
    title: String,
    description: String,
    rows: List<RankingRow>,
    nf: NumberFormat,
    containerTag: String,
    onItemClick: (Int, RankingRow) -> Unit
) {
    val maxConsolidated = rows.maxOfOrNull { it.consolidatedInCdf }?.coerceAtLeast(1.0) ?: 1.0

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(containerTag),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, JuwayotePalette.Border.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = JuwayotePalette.Primary.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, JuwayotePalette.Secondary.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = rows.size.toString(),
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )

            if (rows.isEmpty()) {
                Text(
                    text = "Aucune dépense enregistrée sur cette période.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEachIndexed { index, row ->
                        val rank = index + 1
                        val ratio = (row.consolidatedInCdf / maxConsolidated).toFloat().coerceIn(0.04f, 1f)
                        RankingSubCard(
                            rank = rank,
                            row = row,
                            progressRatio = ratio,
                            nf = nf,
                            testTag = "${containerTag}_item_${row.id}",
                            onClick = { onItemClick(rank, row) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RankingSubCard(
    rank: Int,
    row: RankingRow,
    progressRatio: Float,
    nf: NumberFormat,
    testTag: String,
    onClick: () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progressRatio,
        animationSpec = tween(durationMillis = 360),
        label = "rankingProgress"
    )

    val amountLabel = when {
        row.totalCdf > 0.0 && row.totalUsd > 0.0 ->
            "${nf.format(row.totalCdf)} FC + ${nf.format(row.totalUsd)} USD"
        row.totalUsd > 0.0 ->
            "${nf.format(row.totalUsd)} USD"
        else ->
            "${nf.format(row.totalCdf)} FC"
    }

    val barColor = when (rank) {
        1 -> JuwayotePalette.AccentGold
        2 -> JuwayotePalette.Secondary
        else -> JuwayotePalette.Primary
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(JuwayotePalette.BgPageSolid.copy(alpha = 0.55f))
            .border(1.dp, JuwayotePalette.Border.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp)
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "#$rank",
                color = if (rank == 1) JuwayotePalette.AccentGold else MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp
            )
            Text(
                text = row.name,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = amountLabel,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(JuwayotePalette.Border.copy(alpha = 0.16f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(barColor)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${row.count} opération${if (row.count > 1) "s" else ""}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (row.totalCdf > 0.0 && row.totalUsd > 0.0) {
                    Text(
                        text = "≈ ${nf.format(row.consolidatedInCdf)} FC",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.5.sp
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Voir le détail de ${row.name}",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
