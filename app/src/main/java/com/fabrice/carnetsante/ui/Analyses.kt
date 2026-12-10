package com.fabrice.carnetsante.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabrice.carnetsante.data.Prelevement
import com.fabrice.carnetsante.data.Resultat
import com.fabrice.carnetsante.data.Tendance
import com.fabrice.carnetsante.pdf.ResultatParser

@Composable
fun AnalysesScreen(vm: AppViewModel) {
    var sousOnglet by remember { mutableIntStateOf(0) }
    var detail by remember { mutableStateOf<Prelevement?>(null) }

    val choisirPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importerPdf(uri)
    }

    if (detail != null) {
        DetailPrelevement(vm, detail!!) { detail = null }
        return
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Analyses", style = MaterialTheme.typography.displaySmall)
            IconButton(onClick = { choisirPdf.launch(arrayOf("application/pdf")) }) {
                Icon(Icons.Outlined.UploadFile, "Importer un PDF", tint = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.height(10.dp))
        TabRow(selectedTabIndex = sousOnglet, containerColor = MaterialTheme.colorScheme.background) {
            Tab(selected = sousOnglet == 0, onClick = { sousOnglet = 0 }, text = { Text("Prélèvements") })
            Tab(selected = sousOnglet == 1, onClick = { sousOnglet = 1 }, text = { Text("Tendances") })
        }
        Spacer(Modifier.height(12.dp))
        if (sousOnglet == 0) ListePrelevements(vm) { detail = it } else ListeTendances(vm)
    }
}

@Composable
private fun ListePrelevements(vm: AppViewModel, onOuvrir: (Prelevement) -> Unit) {
    val prelevements by vm.prelevements.collectAsStateWithLifecycle()

    if (prelevements.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(top = 40.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Aucun compte rendu", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Appuie sur l'icône d'import en haut à droite et choisis le PDF du laboratoire. " +
                    "Le fichier est lu sur le téléphone, puis conservé dans l'application.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(prelevements, key = { it.id }) { p ->
            var resultats by remember { mutableStateOf<List<Resultat>>(emptyList()) }
            LaunchedEffect(p.id) { resultats = vm.dao.resultatsDe(p.id) }
            val hors = resultats.count { it.horsNorme }
            Carte {
                Row(
                    Modifier.fillMaxWidth().clickable { onOuvrir(p) },
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            ResultatParser.afficherDate(p.date),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(p.labo, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${resultats.size} analyses", style = MaterialTheme.typography.bodyMedium)
                        if (hors > 0) {
                            Text(
                                "$hors hors norme",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun DetailPrelevement(vm: AppViewModel, p: Prelevement, onRetour: () -> Unit) {
    var resultats by remember { mutableStateOf<List<Resultat>>(emptyList()) }
    var confirmation by remember { mutableStateOf(false) }
    LaunchedEffect(p.id) { resultats = vm.dao.resultatsDe(p.id) }

    Column(Modifier.fillMaxSize().padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onRetour) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Retour") }
            Column {
                Text(ResultatParser.afficherDate(p.date), style = MaterialTheme.typography.headlineSmall)
                Text(p.labo, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            items(resultats, key = { it.id }) { r ->
                val teinte = if (r.horsNorme) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(r.nom, style = MaterialTheme.typography.bodyLarge)
                        val bornes = when {
                            r.refMin != null && r.refMax != null ->
                                "${ResultatParser.afficher(r.refMin!!)} – ${ResultatParser.afficher(r.refMax!!)} ${r.unite}"
                            r.refMax != null -> "≤ ${ResultatParser.afficher(r.refMax!!)} ${r.unite}"
                            else -> ""
                        }
                        if (bornes.isNotBlank()) {
                            Text(bornes, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(
                        "${r.operateur?.let { "$it " }.orEmpty()}${ResultatParser.afficher(r.valeur)} ${r.unite}",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = teinte
                    )
                }
            }
            item {
                Spacer(Modifier.height(18.dp))
                FilledTonalButton(
                    onClick = { confirmation = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Delete, null)
                    Spacer(Modifier.height(0.dp))
                    Text("  Supprimer ce prélèvement")
                }
            }
        }
    }

    if (confirmation) {
        AlertDialog(
            onDismissRequest = { confirmation = false },
            title = { Text("Supprimer ce prélèvement ?") },
            text = {
                Text(
                    "Les ${resultats.size} analyses et le compte rendu PDF du " +
                        "${ResultatParser.afficherDate(p.date)} seront définitivement supprimés.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmation = false
                    vm.supprimerPrelevement(p.id)
                    onRetour()
                }) { Text("Supprimer", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmation = false }) { Text("Annuler") }
            },
        )
    }
}

@Composable
private fun ListeTendances(vm: AppViewModel) {
    val tendances = vm.tendances
    if (tendances.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(top = 40.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Pas encore de tendance", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Deux prélèvements suffisent pour voir une évolution. Importe un second compte rendu.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(tendances, key = { it.code }) { t -> CarteTendance(t) }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun CarteTendance(t: Tendance) {
    Carte {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(t.nom, style = MaterialTheme.typography.titleMedium)
                val ecart = t.ecart
                if (ecart != null) {
                    val signe = if (ecart > 0) "+" else ""
                    Text(
                        "précédent ${ResultatParser.afficher(t.precedent!!.valeur)} · $signe${ResultatParser.afficher(ecart)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                "${t.dernier?.operateur?.let { "$it " }.orEmpty()}${ResultatParser.afficher(t.dernier!!.valeur)} ${t.unite}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (t.horsNorme) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
        }
        if (t.points.size >= 2) {
            Courbe(t.points, horsNorme = t.horsNorme)
        }
    }
}
