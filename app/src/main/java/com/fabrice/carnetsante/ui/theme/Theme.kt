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

// Palette à rôles : sarcelle = structure, menthe = action/santé, corail = hors norme,
// sable = échéance, gris ardoise = texte secondaire.
val Sarcelle = Color(0xFF0F2A2E)
val SarcelleClaire = Color(0xFF16383C)
val Menthe = Color(0xFF4FC3A1)
val MentheFoncee = Color(0xFF1F6F62)
val Corail = Color(0xFFE4735F)
val Sable = Color(0xFFE8C07A)
val Encre = Color(0xFFEAF4F1)
val Ardoise = Color(0xFF9DB8B4)
val FondClair = Color(0xFFF3F8F7)
val SurfaceClaire = Color(0xFFFFFFFF)

private val Sombre = darkColorScheme(
    primary = Menthe,
    onPrimary = Sarcelle,
    secondary = Sable,
    onSecondary = Sarcelle,
    error = Corail,
    onError = Sarcelle,
    background = Sarcelle,
    onBackground = Encre,
    surface = SarcelleClaire,
    onSurface = Encre,
    surfaceVariant = Color(0xFF1E474C),
    onSurfaceVariant = Ardoise
)

private val Clair = lightColorScheme(
    primary = MentheFoncee,
    onPrimary = Color.White,
    secondary = Color(0xFF9A6B12),
    onSecondary = Color.White,
    error = Color(0xFFB23B28),
    onError = Color.White,
    background = FondClair,
    onBackground = Color(0xFF0C2427),
    surface = SurfaceClaire,
    onSurface = Color(0xFF0C2427),
    surfaceVariant = Color(0xFFE2EDEA),
    onSurfaceVariant = Color(0xFF4A6460)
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
