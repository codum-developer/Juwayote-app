package com.example.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Palette de couleurs officielle stricte de Juwayote.
 * Les codes CSS #RRGGBBAA sont convertis au format Android ARGB 0xAARRGGBB :
 * - --bg-page: #28342AD1 -> 0xD128342A
 * - --bg-subtle: #6C96A9DE -> 0xDE6C96A9
 */
object JuwayotePalette {
    val BgPage = Color(0xD128342A)
    val BgPageSolid = Color(0xFF1F2821)
    val BgCard = Color(0xFF4C4C4C)
    val BgSubtle = Color(0xDE6C96A9)
    val TextMain = Color(0xFFFFFFFF)
    val TextMuted = Color(0xFFEBFFFB)
    val Primary = Color(0xFF0F6CBD)
    val Secondary = Color(0xFF6BCDA7)
    val PrimaryDark = Color(0xFF0A4F8C)
    val AccentGold = Color(0xFFB47B00)
    val Danger = Color(0xFFC62828)
    val Success = Color(0xFF1B7A43)
    val Border = Color(0xFFDCE3EC)
}
