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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CurrencyCode
import com.example.ui.theme.JuwayotePalette

@Composable
fun OnboardingScreen(
    onCompleteSetup: (
        currency: CurrencyCode,
        rate: Double,
        pin: String,
        entities: List<String>,
        products: List<String>
    ) -> Unit
) {
    var selectedCurrency by remember { mutableStateOf(CurrencyCode.CDF) }
    var rateText by remember { mutableStateOf("2850") }
    var pinText by remember { mutableStateOf("") }
    var confirmPinText by remember { mutableStateOf("") }
    var entitiesText by remember { mutableStateOf("Moi, Famille, Maison") }
    var productsText by remember { mutableStateOf("Transport, Alimentation, Communication") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(JuwayotePalette.BgPageSolid)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.juwayote_launcher_icon_1796679649336),
                    contentDescription = "Logo Juwayote",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        "Karibu • RDC",
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Bienvenue sur Juwayote",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Text(
                "Configure ton registre hors ligne avant de commencer. Un code PIN à 4 caractères est obligatoire pour protéger l'accès à l'Historique et tes suppressions.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Devise principale par défaut", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CurrencyCode.entries.forEach { code ->
                            FilterChip(
                                selected = selectedCurrency == code,
                                onClick = { selectedCurrency = code },
                                label = { Text(code.symbol) },
                                modifier = Modifier.testTag("onboarding_currency_${code.name.lowercase()}")
                            )
                        }
                    }
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text("Taux de référence (1 USD en FC)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_rate_input")
                    )
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Code PIN obligatoire (4 caractères)", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = pinText,
                        onValueChange = { if (it.length <= 4) pinText = it },
                        label = { Text("Créer le code PIN (4 caractères)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_pin_input")
                    )
                    OutlinedTextField(
                        value = confirmPinText,
                        onValueChange = { if (it.length <= 4) confirmPinText = it },
                        label = { Text("Confirmer le code PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_pin_confirm_input")
                    )
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Entités & Produits initiaux (séparés par virgule)", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = entitiesText,
                        onValueChange = { entitiesText = it },
                        label = { Text("Personnes / Bénéficiaires") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = productsText,
                        onValueChange = { productsText = it },
                        label = { Text("Produits / Motifs") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            errorMsg?.let {
                Text(it, color = JuwayotePalette.Danger, fontWeight = FontWeight.Bold)
            }

            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("onboarding_submit_button"),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                onClick = {
                    val parsedRate = rateText.replace(",", ".").toDoubleOrNull()
                    when {
                        parsedRate == null || parsedRate <= 0 -> errorMsg = "Entre un taux FC/USD valide."
                        pinText.length != 4 -> errorMsg = "Le code PIN doit contenir exactement 4 caractères."
                        pinText != confirmPinText -> errorMsg = "Les deux codes PIN ne correspondent pas."
                        else -> {
                            val entities = entitiesText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                            val products = productsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                            onCompleteSetup(selectedCurrency, parsedRate, pinText, entities, products)
                        }
                    }
                }
            ) {
                Text("Démarrer Juwayote (Sawa !)", fontWeight = FontWeight.Bold)
            }
        }
    }
}
