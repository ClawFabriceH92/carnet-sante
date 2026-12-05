package com.fabrice.carnetsante.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Charte graphique reprise de l'app « Suivi des maux de tête » : violet de
// structure, vert d'action, orange d'alerte douce, rouge de dépassement.
val Violet = Color(0xFF5B6CFF)
val VioletClair = Color(0xFF8C97FF)
val Vert = Color(0xFF2FBF71)
val Orange = Color(0xFFF0A52B)
val Rouge = Color(0xFFEF4D5A)

private val Sombre = darkColorScheme(
    primary = Violet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF232B4A),
    onPrimaryContainer = Color(0xFFDCE1FF),
    secondary = Vert,
    onSecondary = Color(0xFF06120B),
    background = Color(0xFF0B0D13),
    onBackground = Color(0xFFEEF2FF),
    surface = Color(0xFF141824),
    onSurface = Color(0xFFEEF2FF),
    surfaceVariant = Color(0xFF1B2130),
    onSurfaceVariant = Color(0xFFA9B4C9),
    outline = Color(0xFF2A3244),
    error = Rouge
)

private val Clair = lightColorScheme(
    primary = Color(0xFF4353E8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3E7FF),
    onPrimaryContainer = Color(0xFF12173A),
    secondary = Vert,
    onSecondary = Color.White,
    background = Color(0xFFEEF1F8),
    onBackground = Color(0xFF131A2B),
    surface = Color.White,
    onSurface = Color(0xFF131A2B),
    surfaceVariant = Color(0xFFF5F7FD),
    onSurfaceVariant = Color(0xFF68738C),
    outline = Color(0xFFDDE3F0),
    error = Rouge
)

private val Typo = Typography(
    displaySmall = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontSize = 21.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.5.sp, letterSpacing = 0.4.sp)
)

@Composable
fun CarnetTheme(sombre: Boolean = isSystemInDarkTheme(), contenu: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (sombre) Sombre else Clair,
        typography = Typo,
        content = contenu
    )
}
