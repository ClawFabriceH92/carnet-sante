package com.fabrice.carnetsante.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fabrice.carnetsante.data.Prelevement
import com.fabrice.carnetsante.data.Resultat
import com.fabrice.carnetsante.pdf.ResultatParser
import com.fabrice.carnetsante.util.Prefs
import com.fabrice.carnetsante.data.Imc
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun AccueilScreen(vm: AppViewModel, onOnglet: (Int) -> Unit) {
    val prelevements by vm.prelevements.collectAsStateWithLifecycle()
    val jours by vm.jours.collectAsStateWithLifecycle()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val actes by vm.actes.collectAsStateWithLifecycle()
    val choisirPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importerPdf(uri)
    }

    val dernier = prelevements.firstOrNull()
    var resultats by remember { mutableStateOf<List<Resultat>>(emptyList()) }
    LaunchedEffect(dernier?.id) {
        resultats = dernier?.let { vm.dao.resultatsDe(it.id) } ?: emptyList()
    }

    val sept = jours.filter { it.date >= LocalDate.now().minusDays(7).toString() }
    val pasMoyen = sept.mapNotNull { it.pas }.takeIf { it.isNotEmpty() }?.average()?.toInt()
    val sommeilMoyen = sept.mapNotNull { it.sommeilMin }.takeIf { it.isNotEmpty() }?.average()?.toInt()
    val fcMin = sept.mapNotNull { it.fcRepos }.minOrNull()
    val prochainControle = actes.mapNotNull { it.prochainControle }.maxOrNull()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Carnet Santé", style = MaterialTheme.typography.displaySmall)
        Text(
            LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH))
                .replaceFirstChar { it.uppercase() } + " · données sur ce téléphone",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        val groupe = Prefs.groupeSanguin(ctx)
        if (groupe.isNotBlank()) {
            Carte("Profil") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Statistique(groupe, "groupe sanguin")
                    val taille = Prefs.taille(ctx)
                    val poidsDernier = jours.firstOrNull { it.poidsKg != null }?.poidsKg
                    val imc = Imc.calculer(poidsDernier, if (taille > 0) taille else null)
                    if (imc != null) Statistique(ResultatParser.afficher(imc), "IMC (kg/m²)")
                }
            }
        }

        Carte("Dernier prélèvement") {
            if (dernier == null) {
                Text("Aucun compte rendu importé.", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Importe un PDF de laboratoire : les analyses sont lues sur l'appareil, sans envoi.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    ResultatParser.afficherDate(dernier.date),
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(dernier.labo, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val hors = resultats.filter { it.horsNorme }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Statistique("${resultats.size}", "analyses")
                    Statistique(
                        "${hors.size}", "hors norme",
                        teinte = if (hors.isEmpty()) null else MaterialTheme.colorScheme.error
                    )
                }
                if (hors.isNotEmpty()) {
                    val noms = hors.take(2).joinToString(", ") { it.nom }
                    val reste = (hors.size - 2).takeIf { it > 0 }
                    Text(
                        "À surveiller : $noms" + (reste?.let { " et $it autre${if (it > 1) "s" else ""}" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                FilledTonalButton(onClick = { onOnglet(1) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Voir les analyses")
                }
            }
        }

        Carte("7 derniers jours") {
            if (sept.isEmpty()) {
                Text(
                    "Aucune donnée Garmin. Autorise Health Connect dans l'onglet Santé.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Statistique(pasMoyen?.let { "$it" } ?: "—", "pas / jour")
                    Statistique(sommeilMoyen?.let { "${it / 60}h${"%02d".format(it % 60)}" } ?: "—", "sommeil")
                    Statistique(fcMin?.let { "$it" } ?: "—", "FC min")
                }
            }
        }

        Carte("Dentaire") {
            Text(
                prochainControle?.let { "Prochain contrôle : ${ResultatParser.afficherDate(it)}" }
                    ?: "Aucun contrôle planifié.",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                "${actes.size} acte(s) enregistré(s)",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(2.dp))
        Button(onClick = { choisirPdf.launch(arrayOf("application/pdf")) }, modifier = Modifier.fillMaxWidth()) {
            Text("Importer un compte rendu")
        }
    }
}


