package com.minus.signalmeter.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.minus.signalmeter.data.Zone

val Ink = Color(0xFF0A0E13)
val Panel = Color(0xFF151C24)
val Line = Color(0xFF2B3743)
val Paper = Color(0xFFF4F7FA)
val Soft = Color(0xFFB4C0CC)

val Zone.color: Color get() = Color(argb)

private val base = Typography()
private val type = base.copy(
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
)

/** Dark only: near-black with bright text keeps the most contrast outdoors. */
@Composable
fun SignalTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Paper,
            onPrimary = Ink,
            primaryContainer = Paper,
            onPrimaryContainer = Ink,
            secondary = Soft,
            onSecondary = Ink,
            secondaryContainer = Line,
            onSecondaryContainer = Paper,
            background = Ink,
            onBackground = Paper,
            surface = Ink,
            onSurface = Paper,
            surfaceVariant = Line,
            onSurfaceVariant = Soft,
            surfaceContainerLowest = Ink,
            surfaceContainerLow = Panel,
            surfaceContainer = Panel,
            surfaceContainerHigh = Panel,
            surfaceContainerHighest = Line,
            outline = Color(0xFF7C8A99),
            outlineVariant = Line,
        ),
        typography = type,
        content = content,
    )
}
