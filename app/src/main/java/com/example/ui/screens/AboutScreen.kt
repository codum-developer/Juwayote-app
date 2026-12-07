package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.JuwayotePalette

@Composable
fun AboutScreen(
    authorNotes: String,
    onSaveAuthorNotes: (String) -> Unit
) {
    var notesDraft by remember(authorNotes) { mutableStateOf(authorNotes) }
    var editingNotes by remember { mutableStateOf(false) }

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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.juwayote_launcher_icon_1796679649336),
                    contentDescription = "Icône Juwayote",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        "Juwayote",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        "Karibu • RDC",
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Juwa yote qui veut dire \"Savoir tout\" ou \"tous savoir\" en français, Et une Registre personnel et quotidien de suivi des sorties d'argent en Franc congolais (CDF) et Dollar américain (USD), pensé pour fonctionner sans connexion internet.",
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Pourquoi Juwayote ?",
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        "Chaque sortie d'argent compte : savoir qui a pris ou dépensé l'argent, combien, dans quelle devise et pourquoi permet de garder une vision claire mois après mois, ou sur n'importe quelle période.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "• Hors ligne d'abord : base locale performante avec support de grands volumes de données (jusqu'à 1 Go+ selon l'espace disponible).",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp
                    )
                    Text(
                        "• Rapports & classements : suivi mensuel par défaut, consultation libre à tout moment, totaux CDF/USD et classement des entités et motifs.",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp
                    )
                    Text(
                        "• Sauvegarde flexible : export/import JSON local et sauvegarde/restauration Cloud optionnelle.",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp
                    )
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Développement", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("• Conçu par : Codum (L'auteur)", color = MaterialTheme.colorScheme.onSurface)
                    Text("• Développé par : L'IA Gemini", color = MaterialTheme.colorScheme.onSurface)
                    Text("• Compilé et mis en ligne par : Codum (L'auteur)", color = MaterialTheme.colorScheme.onSurface)

                    Spacer(Modifier.height(6.dp))
                    Text("Outils utilisés", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("• Gemini : Pour coder", color = MaterialTheme.colorScheme.onSurface)
                    Text("• SPCK Editor : Pour éditer et concevoir la mise à jour", color = MaterialTheme.colorScheme.onSurface)
                    Text("• GitHub : Pour compiler et héberger le code", color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        "• Architecture 100 % native Android en Kotlin (Jetpack Compose, Material 3, Room SQLite).",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.5.sp
                    )
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Auteur", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        "Codum de son vrai nom : Alain Mat Jason est un informaticien de longue date qui combat d'abord d'autres circonstances de la vie avant de s'attaquer à de vrais et lourds projets/compétences en informatique.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Notes personnelles de l'auteur", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                        TextButton(
                            onClick = { editingNotes = !editingNotes },
                            modifier = Modifier.testTag("about_edit_notes_button")
                        ) {
                            Text(if (editingNotes) "Fermer" else "Éditer")
                        }
                    }
                    if (editingNotes) {
                        OutlinedTextField(
                            value = notesDraft,
                            onValueChange = { notesDraft = it },
                            label = { Text("Tes notes personnelles") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(onClick = {
                            onSaveAuthorNotes(notesDraft)
                            editingNotes = false
                        }) { Text("Enregistrer les notes") }
                    } else if (authorNotes.isNotBlank()) {
                        Text(authorNotes, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Projet : Juwayote • Édition mobile & web / Android natif Kotlin",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
                Text(
                    "Actuellement disponible qu'en APK sur Android",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
                Text(
                    "Last update: 2026 12 06",
                    color = MaterialTheme.colorScheme.secondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
