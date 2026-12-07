package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DailyTotalRow
import com.example.ui.theme.JuwayotePalette
import java.text.NumberFormat
import java.util.Locale

/**
 * Graphique comparatif des dépenses quotidiennes sur la période sélectionnée,
 * mettant en valeur le Jour Record avec une couleur dorée et un badge dédié.
 */
@Composable
fun DailyComparisonChart(
    dailyTotals: List<DailyTotalRow>,
    recordDay: DailyTotalRow?
) {
    val nf = NumberFormat.getNumberInstance(Locale.FRANCE)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Graphique comparatif quotidien",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        if (recordDay != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(JuwayotePalette.AccentGold.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                    .border(1.dp, JuwayotePalette.AccentGold, RoundedCornerShape(12.dp))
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
                        text = "Jour record : ${recordDay.dayKey}",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    )
                    Text(
                        text = "Montant record : ${nf.format(recordDay.consolidatedInCdf)} FC (${nf.format(recordDay.totalCdf)} FC + ${nf.format(recordDay.totalUsd)} USD)",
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
        val barWidthDp = 34.dp
        val chartWidth = (dailyTotals.size * 48).coerceAtLeast(290).dp

        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            Column {
                Canvas(
                    modifier = Modifier
                        .width(chartWidth)
                        .height(170.dp)
                        .padding(top = 12.dp)
                ) {
                    val slotWidth = size.width / dailyTotals.size
                    val barW = barWidthDp.toPx().coerceAtMost(slotWidth * 0.7f)

                    dailyTotals.forEachIndexed { idx, row ->
                        val ratio = (row.consolidatedInCdf / maxVal).toFloat().coerceIn(0.05f, 1f)
                        val barH = size.height * ratio
                        val x = idx * slotWidth + (slotWidth - barW) / 2f
                        val y = size.height - barH
                        val isRecord = recordDay?.dayKey == row.dayKey

                        drawRoundRect(
                            color = if (isRecord) JuwayotePalette.AccentGold else JuwayotePalette.Secondary,
                            topLeft = Offset(x, y),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.width(chartWidth)) {
                    dailyTotals.forEach { row ->
                        val isRecord = recordDay?.dayKey == row.dayKey
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = row.dayKey.takeLast(5),
                                color = if (isRecord) JuwayotePalette.AccentGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 10.sp,
                                fontWeight = if (isRecord) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }
}
