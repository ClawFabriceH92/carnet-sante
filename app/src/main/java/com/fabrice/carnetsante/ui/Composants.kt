package com.fabrice.carnetsante.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fabrice.carnetsante.data.PointMesure

/** Carte de section : titre discret, contenu dense. */
@Composable
fun Carte(
    titre: String? = null,
    modifier: Modifier = Modifier,
    contenu: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (titre != null) {
                Text(
                    titre.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            contenu()
        }
    }
}

/** Chiffre clé : valeur en grand, libellé dessous. */
@Composable
fun Statistique(valeur: String, libelle: String, modifier: Modifier = Modifier, teinte: Color? = null) {
    Column(modifier) {
        Text(
            valeur,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
            color = teinte ?: MaterialTheme.colorScheme.onSurface
        )
        Text(libelle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Courbe de tendance minimale, sans dépendance : normalise les valeurs, dessine
 * la ligne et les points, et trace la bande de norme quand elle est connue.
 */
@Composable
fun Courbe(
    points: List<PointMesure>,
    modifier: Modifier = Modifier,
    hauteur: Int = 72,
    horsNorme: Boolean = false
) {
    val couleur = if (horsNorme) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val fondBande = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
    val refMin = points.mapNotNull { it.refMin }.firstOrNull()
    val refMax = points.mapNotNull { it.refMax }.firstOrNull()

    Canvas(modifier.fillMaxWidth().height(hauteur.dp)) {
        if (points.size < 2) return@Canvas
        val valeurs = points.map { it.valeur }
        val bas = minOf(valeurs.min(), refMin ?: valeurs.min())
        val haut = maxOf(valeurs.max(), refMax ?: valeurs.max())
        val marge = ((haut - bas) * 0.15).takeIf { it > 0 } ?: 1.0
        val y = { v: Double -> (size.height * (1 - (v - (bas - marge)) / ((haut + marge) - (bas - marge)))).toFloat() }
        val x = { i: Int -> size.width * i / (points.size - 1).toFloat() }

        if (refMin != null && refMax != null) {
            drawRect(
                color = fondBande,
                topLeft = Offset(0f, y(refMax)),
                size = androidx.compose.ui.geometry.Size(size.width, (y(refMin) - y(refMax)).coerceAtLeast(1f))
            )
        }
        val chemin = Path()
        points.forEachIndexed { i, p ->
            if (i == 0) chemin.moveTo(x(i), y(p.valeur)) else chemin.lineTo(x(i), y(p.valeur))
        }
        drawPath(chemin, couleur, style = Stroke(width = 2.6f))
        points.forEachIndexed { i, p -> drawCircle(couleur, radius = 3.2f, center = Offset(x(i), y(p.valeur))) }
    }
}

/** Ligne « libellé … valeur » avec unité discrète. */
@Composable
fun LigneValeur(libelle: String, valeur: String, modifier: Modifier = Modifier, teinte: Color? = null) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(libelle, style = MaterialTheme.typography.bodyLarge)
        Text(
            valeur,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = teinte ?: MaterialTheme.colorScheme.onSurface
        )
    }
}
