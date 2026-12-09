package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DailyTotalRow
import com.example.ui.theme.JuwayotePalette
import java.text.NumberFormat
import java.util.Locale

/**
 * Graphique comparatif interactif des dépenses quotidiennes sur la période sélectionnée :
 * - Met en valeur le Jour Record avec une couleur dorée et un badge dédié.
 * - Permet de toucher chaque colonne/ligne du graphique pour afficher le montant détaillé du jour.
 */
@Composable
fun DailyComparisonChart(
    dailyTotals: List<DailyTotalRow>,
    recordDay: DailyTotalRow?
) {
    val nf = remember {
        NumberFormat.getNumberInstance(Locale.FRANCE).apply {
            maximumFractionDigits = 2
        }
    }

    var selectedDayKey by remember(dailyTotals) { mutableStateOf<String?>(null) }

    LaunchedEffect(dailyTotals) {
        if (selectedDayKey != null && dailyTotals.none { it.dayKey == selectedDayKey }) {
            selectedDayKey = null
        }
    }

    val selectedDay = remember(dailyTotals, selectedDayKey) {
        dailyTotals.firstOrNull { it.dayKey == selectedDayKey }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(18.dp))
            .border(1.dp, JuwayotePalette.Border.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
            .padding(16.dp)
            .testTag("daily_comparison_chart"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Graphique de record journalier",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.TouchApp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Interactif",
                    color = MaterialTheme.colorScheme.secondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (recordDay != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(JuwayotePalette.AccentGold.copy(alpha = 0.24f))
                    .border(1.dp, JuwayotePalette.AccentGold, RoundedCornerShape(12.dp))
                    .clickable {
                        selectedDayKey = if (selectedDayKey == recordDay.dayKey) null else recordDay.dayKey
                    }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = "Jour record",
                    tint = JuwayotePalette.AccentGold
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Jour record : ${formatDayFull(recordDay.dayKey)}",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    )
                    Text(
                        text = "Somme record : ${nf.format(recordDay.consolidatedInCdf)} FC (${nf.format(recordDay.totalCdf)} FC + ${nf.format(recordDay.totalUsd)} USD)",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
            }
        }

        if (dailyTotals.isEmpty()) {
            Text(
                text = "Aucune dépense enregistrée sur cette période pour tracer le graphique.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
            return
        }

        val maxVal = dailyTotals.maxOf { it.consolidatedInCdf }.coerceAtLeast(1.0)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            dailyTotals.forEach { row ->
                val isRecord = recordDay?.dayKey == row.dayKey
                val isSelected = selectedDayKey == row.dayKey
                val targetRatio = (row.consolidatedInCdf / maxVal).toFloat().coerceIn(0.06f, 1f)
                val animatedRatio by animateFloatAsState(
                    targetValue = targetRatio,
                    animationSpec = tween(durationMillis = 320),
                    label = "barRatio"
                )

                val barColor = when {
                    isSelected -> JuwayotePalette.Primary
                    isRecord -> JuwayotePalette.AccentGold
                    else -> JuwayotePalette.Secondary
                }

                Column(
                    modifier = Modifier
                        .width(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isSelected) JuwayotePalette.Primary.copy(alpha = 0.22f)
                            else JuwayotePalette.BgPageSolid.copy(alpha = 0.35f)
                        )
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) JuwayotePalette.Primary else JuwayotePalette.Border.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            selectedDayKey = if (isSelected) null else row.dayKey
                        }
                        .padding(horizontal = 6.dp, vertical = 8.dp)
                        .testTag("chart_day_${row.dayKey}"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .width(24.dp)
                                .fillMaxHeight(animatedRatio)
                                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                                .background(barColor)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = formatDayShort(row.dayKey),
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.onSurface
                            isRecord -> JuwayotePalette.AccentGold
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontSize = 11.sp,
                        fontWeight = if (isSelected || isRecord) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = selectedDay != null,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(150))
        ) {
            selectedDay?.let { day ->
                val isRecordSelected = recordDay?.dayKey == day.dayKey
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chart_selected_day_detail"),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = JuwayotePalette.BgPageSolid.copy(alpha = 0.78f)
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isRecordSelected) JuwayotePalette.AccentGold else JuwayotePalette.Primary
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarToday,
                                    contentDescription = null,
                                    tint = if (isRecordSelected) JuwayotePalette.AccentGold else JuwayotePalette.Secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Dépense du ${formatDayFull(day.dayKey)}",
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                )
                            }
                            if (isRecordSelected) {
                                Text(
                                    text = "Jour record",
                                    color = JuwayotePalette.AccentGold,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                        Text(
                            text = "Somme totale : ${nf.format(day.consolidatedInCdf)} FC",
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "Détail : ${nf.format(day.totalCdf)} FC  •  ${nf.format(day.totalUsd)} USD",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.5.sp
                        )
                    }
                }
            }
        }

        if (selectedDay == null) {
            Text(
                text = "Touche une colonne du graphique pour afficher la somme dépensée ce jour-là.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        }
    }
}

private fun formatDayShort(dayKey: String): String {
    val parts = dayKey.split("-")
    return if (parts.size == 3) "${parts[2]}/${parts[1]}" else dayKey.takeLast(5)
}

private fun formatDayFull(dayKey: String): String {
    val parts = dayKey.split("-")
    return if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else dayKey
}
