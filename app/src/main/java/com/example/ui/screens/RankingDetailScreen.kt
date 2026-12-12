package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CurrencyCode
import com.example.data.local.ExpenseWithDetails
import com.example.ui.RankingCategory
import com.example.ui.RankingDetailState
import com.example.ui.theme.JuwayotePalette
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Écran de détail d'un élément du classement (Entité ou Motif) sur la période active.
 * - Depuis le classement par entité : affiche chaque opération avec son motif, sa somme, sa date et sa note.
 * - Depuis le classement par motif : affiche chaque opération avec son entité, sa somme, sa date et sa note.
 */
@Composable
fun RankingDetailScreen(
    detail: RankingDetailState,
    onBack: () -> Unit
) {
    // Intercepte le bouton Retour système pour revenir à la vue d'ensemble des Rapports
    BackHandler(onBack = onBack)

    val nf = remember {
        NumberFormat.getNumberInstance(Locale.FRANCE).apply {
            maximumFractionDigits = 2
        }
    }
    val dateFmt = remember { SimpleDateFormat("dd/MM/yyyy 'à' HH:mm", Locale.FRANCE) }

    val rankAccent = when (detail.rank) {
        1 -> JuwayotePalette.AccentGold
        2 -> JuwayotePalette.Secondary
        else -> JuwayotePalette.Primary
    }

    val isEntityCategory = detail.category == RankingCategory.ENTITY
    val categoryLabel = if (isEntityCategory) "Entité / Personne" else "Motif"
    val breakdownTitle = if (isEntityCategory) {
        "Opérations par motif (${detail.operations.size})"
    } else {
        "Opérations par personne / entité (${detail.operations.size})"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(JuwayotePalette.BgPage)
            .testTag("ranking_detail_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
        ) {
            // Barre supérieure de navigation avec bouton Retour (cible >= 48dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ranking_detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Retour aux rapports",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = detail.row.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$categoryLabel • ${detail.periodLabel}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Carte de synthèse de l'entité ou du motif sélectionné
                item(key = "hero_summary") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.2.dp, rankAccent.copy(alpha = 0.55f))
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = rankAccent.copy(alpha = 0.2f),
                                        border = BorderStroke(1.dp, rankAccent.copy(alpha = 0.7f))
                                    ) {
                                        Text(
                                            text = "Rang #${detail.rank}",
                                            color = rankAccent,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.5.sp,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = JuwayotePalette.BgPageSolid.copy(alpha = 0.6f)
                                    ) {
                                        Text(
                                            text = "${detail.row.count} opération${if (detail.row.count > 1) "s" else ""}",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (detail.row.totalCdf > 0.0 || detail.row.totalUsd == 0.0) {
                                    DetailCurrencyBox(
                                        label = "Total Franc congolais",
                                        value = "${nf.format(detail.row.totalCdf)} FC",
                                        accent = JuwayotePalette.Secondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (detail.row.totalUsd > 0.0 || detail.row.totalCdf == 0.0) {
                                    DetailCurrencyBox(
                                        label = "Total Dollar américain",
                                        value = "${nf.format(detail.row.totalUsd)} USD",
                                        accent = JuwayotePalette.Primary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            if (detail.row.totalCdf > 0.0 && detail.row.totalUsd > 0.0) {
                                Text(
                                    text = "Total consolidé : ≈ ${nf.format(detail.row.consolidatedInCdf)} FC",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                item(key = "section_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = breakdownTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                if (detail.isLoading) {
                    item(key = "loading_state") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                } else if (detail.operations.isEmpty()) {
                    item(key = "empty_state") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Text(
                                text = "Aucune opération trouvée sur cette période.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = detail.operations,
                        key = { _, exp -> exp.id }
                    ) { index, exp ->
                        OperationDetailCard(
                            index = index + 1,
                            expense = exp,
                            showProductAsPrimary = isEntityCategory,
                            nf = nf,
                            dateFormatted = dateFmt.format(Date(exp.timestamp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailCurrencyBox(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(JuwayotePalette.BgPageSolid.copy(alpha = 0.65f))
            .border(1.dp, JuwayotePalette.Border.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            color = accent,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OperationDetailCard(
    index: Int,
    expense: ExpenseWithDetails,
    showProductAsPrimary: Boolean,
    nf: NumberFormat,
    dateFormatted: String
) {
    // Si on vient d'une entité (ex. Alain), on met en avant le motif.
    // Si on vient d'un motif (ex. Transport), on met en avant l'entité/personne.
    val primaryLabel = if (showProductAsPrimary) expense.productName else expense.entityName
    val secondaryLabel = if (showProductAsPrimary) expense.entityName else expense.productName
    val primaryIcon = if (showProductAsPrimary) Icons.Rounded.Category else Icons.Rounded.Person
    val amountColor = if (expense.currency == CurrencyCode.CDF) {
        JuwayotePalette.Secondary
    } else {
        JuwayotePalette.Primary
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ranking_detail_operation_${expense.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, JuwayotePalette.Border.copy(alpha = 0.2f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(JuwayotePalette.Primary.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = primaryIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "#$index • $primaryLabel",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (showProductAsPrimary) "Entité : $secondaryLabel" else "Motif : $secondaryLabel",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(4.dp))

                Text(
                    text = "${nf.format(expense.amount)} ${expense.currency.symbol}",
                    color = amountColor,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarToday,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = dateFormatted,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }

            if (expense.note.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = JuwayotePalette.BgPageSolid.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = expense.note,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.5.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
