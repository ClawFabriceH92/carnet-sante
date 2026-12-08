package com.fabrice.carnetsante.cephalees.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fabrice.carnetsante.cephalees.data.Crise
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FORMAT_MOIS = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRANCE)
private val FORMAT_JOUR = DateTimeFormatter.ofPattern("d MMMM", Locale.FRANCE)
private val INITIALES_JOURS = listOf("L", "M", "M", "J", "V", "S", "D")

/** Niveau maximal et nombre de crises pour une journée. */
private data class JourCrise(val niveauMax: Int, val nombre: Int)

private fun localDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

/**
 * Jours couverts par une crise. Une crise non clôturée court jusqu'à aujourd'hui,
 * une crise à cheval sur minuit colore les deux journées.
 */
private fun joursCouverts(crise: Crise, aujourdHui: LocalDate): ClosedRange<LocalDate> {
    val debut = localDate(crise.debutLe)
    val fin = crise.finLe?.let { localDate(it) } ?: aujourdHui
    return debut..maxOf(debut, fin)
}

/**
 * Calendrier mensuel des crises : une case par jour, colorée selon l'intensité
 * maximale de la journée, avec navigation d'un mois à l'autre. Le jour
 * sélectionné affiche le détail sous la grille.
 */
@Composable
fun CalendrierMois(crises: List<Crise>) {
    val aujourdHui = LocalDate.now()
    var mois by remember { mutableStateOf(YearMonth.from(aujourdHui)) }
    var selection by remember { mutableStateOf(aujourdHui) }

    val parJour = remember(crises, aujourdHui) {
        val cumul = mutableMapOf<LocalDate, JourCrise>()
        crises.forEach { crise ->
            val couverts = joursCouverts(crise, aujourdHui)
            var jour = couverts.start
            while (!jour.isAfter(couverts.endInclusive)) {
                val ancien = cumul[jour]
                cumul[jour] = JourCrise(
                    niveauMax = maxOf(ancien?.niveauMax ?: 0, crise.niveau),
                    nombre = (ancien?.nombre ?: 0) + 1,
                )
                jour = jour.plusDays(1)
            }
        }
        cumul
    }

    val premier = mois.atDay(1)
    val decalage = premier.dayOfWeek.value - 1
    val nbJours = mois.lengthOfMonth()
    val lignes = (decalage + nbJours + 6) / 7
    val joursDuMois = parJour.keys.count { YearMonth.from(it) == mois }

    Section("Calendrier", if (joursDuMois == 0) "aucune crise" else "$joursDuMois jour${if (joursDuMois > 1) "s" else ""}") {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { mois = mois.minusMonths(1); selection = mois.atDay(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mois précédent")
            }
            Text(
                mois.format(FORMAT_MOIS).replaceFirstChar { it.uppercase() },
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            IconButton(onClick = { mois = mois.plusMonths(1); selection = mois.atDay(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Mois suivant")
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            INITIALES_JOURS.forEach { initiale ->
                Text(
                    initiale,
                    modifier = Modifier.weight(1f),
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(4.dp))

        for (ligne in 0 until lignes) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (colonne in 0 until 7) {
                    val numero = ligne * 7 + colonne - decalage + 1
                    val jour = if (numero in 1..nbJours) mois.atDay(numero) else null
                    if (jour == null) {
                        Spacer(Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val info = parJour[jour]
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    when {
                                        info != null -> couleurNiveau(info.niveauMax)
                                        else -> MaterialTheme.colorScheme.surface
                                    }
                                )
                                .border(
                                    width = if (jour == selection) 2.dp else 1.dp,
                                    color = when {
                                        jour == selection -> MaterialTheme.colorScheme.primary
                                        jour == aujourdHui -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    },
                                    shape = RoundedCornerShape(9.dp),
                                )
                                .clickable { selection = jour },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                numero.toString(),
                                fontSize = 11.sp,
                                fontWeight = if (jour == aujourdHui) FontWeight.Bold else FontWeight.Normal,
                                color = if (info != null) Color.White else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PastilleCalendrier(couleurNiveau(2))
            Text("1-3", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PastilleCalendrier(couleurNiveau(5))
            Text("4-6", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PastilleCalendrier(couleurNiveau(8))
            Text("7-10", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PastilleCalendrier(Color.Transparent, bordure = MaterialTheme.colorScheme.outlineVariant)
            Text("rien", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        val infoSelection = parJour[selection]
        Spacer(Modifier.height(4.dp))
        Text(
            selection.format(FORMAT_JOUR) + " : " + when {
                infoSelection == null -> "aucune crise"
                infoSelection.nombre == 1 -> "1 crise, intensité ${infoSelection.niveauMax}/10"
                else -> "${infoSelection.nombre} crises, intensité max ${infoSelection.niveauMax}/10"
            },
            fontSize = 11.sp,
            color = if (infoSelection == null) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun PastilleCalendrier(fond: Color, bordure: Color = fond) {
    Box(
        Modifier
            .size(10.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(fond)
            .border(1.dp, bordure, RoundedCornerShape(3.dp)),
    )
}
