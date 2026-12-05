package com.fabrice.carnetsante.cephalees.ui

import androidx.compose.ui.graphics.Color

// Échelle de douleur reprise de l'app d'origine : vert -> orange -> rouge.
private val VertNiveau = Color(0xFF2FBF71)
private val OrangeNiveau = Color(0xFFF0A52B)
private val RougeNiveau = Color(0xFFEF4D5A)

/** Couleur de l'échelle de douleur, du vert au rouge. */
fun couleurNiveau(niveau: Int): Color = when {
    niveau <= 1 -> VertNiveau
    niveau <= 3 -> Color(0xFF79C94A)
    niveau <= 4 -> Color(0xFFD7C62C)
    niveau <= 6 -> OrangeNiveau
    niveau <= 8 -> Color(0xFFF28C28)
    else -> RougeNiveau
}

/** Teinte des avertissements (seuils de céphalée par abus médicamenteux). */
fun couleurAlerte(): Color = OrangeNiveau
