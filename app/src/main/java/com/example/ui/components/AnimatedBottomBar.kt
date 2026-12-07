package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.AppDestination
import com.example.ui.theme.JuwayotePalette

private fun AppDestination.icon(): ImageVector = when (this) {
    AppDestination.HOME -> Icons.Rounded.AddCard
    AppDestination.HISTORY -> Icons.Rounded.LockClock
    AppDestination.REPORTS -> Icons.Rounded.BarChart
    AppDestination.SETTINGS -> Icons.Rounded.Settings
    AppDestination.ABOUT -> Icons.Rounded.Info
}

private fun AppDestination.testTagName(): String = when (this) {
    AppDestination.HOME -> "nav_tab_home"
    AppDestination.HISTORY -> "nav_tab_history"
    AppDestination.REPORTS -> "nav_tab_reports"
    AppDestination.SETTINGS -> "nav_tab_settings"
    AppDestination.ABOUT -> "nav_tab_about"
}

/**
 * Barre de navigation inférieure animée respectant les zones sûres système
 * et une cible tactile minimale de 48dp.
 */
@Composable
fun AnimatedBottomBar(
    currentTab: AppDestination,
    onSelect: (AppDestination) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppDestination.entries.forEach { tab ->
            val selected = tab == currentTab
            val scale by animateFloatAsState(
                targetValue = if (selected) 1.15f else 1f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "navIconScale"
            )
            val pillColor by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                label = "navPillColor"
            )
            val contentColor by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else JuwayotePalette.TextMuted.copy(alpha = 0.8f),
                label = "navContentColor"
            )
            val topOffset by animateDpAsState(
                targetValue = if (selected) 0.dp else 2.dp,
                label = "navTopOffset"
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(pillColor)
                    .clickable { onSelect(tab) }
                    .testTag(tab.testTagName())
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = tab.icon(),
                    contentDescription = tab.label,
                    tint = contentColor,
                    modifier = Modifier
                        .padding(top = topOffset)
                        .size(22.dp)
                        .scale(scale)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = tab.label,
                    color = contentColor,
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
