package com.fabrice.carnetsante.ui

import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabrice.carnetsante.data.Imc
import com.fabrice.carnetsante.data.Jour
import com.fabrice.carnetsante.data.PointMesure
import com.fabrice.carnetsante.health.HealthSync
import com.fabrice.carnetsante.pdf.ResultatParser
import com.fabrice.carnetsante.util.Prefs
import java.time.LocalDate

@Composable
fun SanteScreen(vm: AppViewModel) {
    val jours by vm.jours.collectAsStateWithLifecycle()
    val ctx = LocalContext.current

    val demander = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) {
        vm.verifierHealthConnect()
        if (!vm.hcAccordees) {
            vm.message = "Health Connect n'a rien accordé. Ouvre Health Connect > Applications > Carnet Santé pour autoriser à la main."
        }
    }

    var inventaire by remember { mutableStateOf<HealthSync.Inventaire?>(null) }
    LaunchedEffect(vm.hcAccordees) {
        inventaire = runCatching {
            if (vm.hcAccordees) HealthSync.inventaire(ctx) else null
        }.getOrNull()
    }

    val recents = jours.take(30).sortedBy { it.date }
    val pasMoyens = recents.mapNotNull { it.pas }.takeIf { it.isNotEmpty() }?.average()?.toInt()
    val sommeilMoyen = recents.mapNotNull { it.sommeilMin }.takeIf { it.isNotEmpty() }?.average()?.toInt()
    val poids = recents.mapNotNull { it.poidsKg }.lastOrNull()

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Text("Santé", style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(top = 18.dp))
        Text(
            "Garmin via Health Connect · lecture seule",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Carte("Health Connect") {
                    val etat = when {
                        !vm.hcDisponible -> "Health Connect non installé sur ce téléphone."
                        vm.hcAccordees -> "Autorisations accordées."
                        else -> "Autorisations à accorder pour lire les données Garmin."
                    }
                    Text(etat, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Garmin Connect doit avoir l'option « Health Connect » activée (Garmin Connect > Paramètres > Santé Connect).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!vm.hcAccordees) {
                            Button(
                                onClick = { demander.launch(HealthSync.permissions) },
                                modifier = Modifier.weight(1f),
                                enabled = vm.hcDisponible
                            ) { Text("Autoriser") }
                        }
                        FilledTonalButton(
                            onClick = { vm.synchroniserGarmin() },
                            modifier = Modifier.weight(1f),
                            enabled = vm.hcAccordees && !vm.occupe
                        ) { Text(if (vm.occupe) "Synchro…" else "Synchroniser") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                // Un intent non resolu leve sans rien afficher :
                                // on teste la cible AVANT, et on le dit sinon.
                                if (!ouvrirHealthConnect(ctx)) {
                                    vm.message = "Aucun ecran Health Connect accessible sur ce telephone. " +
                                        "Passe par Reglages > Applications > Health Connect."
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Ouvrir Health Connect") }
                        OutlinedButton(
                            onClick = { demander.launch(HealthSync.permissions) },
                            modifier = Modifier.weight(1f),
                            enabled = vm.hcDisponible
                        ) { Text("Autorisations") }
                    }
                }
            }

            item {
                inventaire?.let { inv ->
                    Carte("Ce que Garmin envoie (30 jours)") {
                        inv.lignes.forEach { (type, n) ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(type, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    if (n == 0) "aucun" else "$n",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (n == 0) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        val manquePas = inv.nombre("Pas") == 0
                        val manqueSommeil = inv.nombre("Sommeil") == 0
                        if (manquePas || manqueSommeil) {
                            Text(
                                buildString {
                                    append("Garmin n'envoie pas ")
                                    append(listOfNotNull(
                                        "les pas".takeIf { manquePas },
                                        "le sommeil".takeIf { manqueSommeil }
                                    ).joinToString(" ni "))
                                    append(" à Health Connect. À vérifier dans Garmin Connect : Paramètres > Santé Connect, puis rouvrir l'app pour resynchroniser.")
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            item {
                CartePoids(vm, recents)
            }

            item {
                val taille = Prefs.taille(ctx)
                val poidsRecent = recents.mapNotNull { it.poidsKg }.lastOrNull()
                val imc = Imc.calculer(poidsRecent, if (taille > 0) taille else null)
                Carte("Indice de masse corporelle") {
                    if (imc == null) {
                        Text(
                            if (taille == 0) "Renseigne ta taille dans Réglages et synchronise ton poids Garmin."
                            else "Pas de poids récent. Synchronise Health Connect.",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    } else {
                        val q = Imc.qualifier(imc)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Statistique(
                                ResultatParser.afficher(imc),
                                "IMC (kg/m²)",
                                teinte = when (q.teinte) {
                                    Imc.TEINTE_ALERTE -> MaterialTheme.colorScheme.error
                                    Imc.TEINTE_ATTENTION -> com.fabrice.carnetsante.ui.theme.Orange
                                    else -> MaterialTheme.colorScheme.primary
                                }
                            )
                            Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                                Text(q.categorie, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${ResultatParser.afficher(poidsRecent!!)} kg · $taille cm",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            "Repères OMS. Ne tient pas compte de la masse musculaire.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Carte("30 derniers jours") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Statistique(pasMoyens?.toString() ?: "—", "pas / jour")
                        Statistique(
                            sommeilMoyen?.let { "${it / 60}h${"%02d".format(it % 60)}" } ?: "—",
                            "sommeil moyen"
                        )
                        Statistique(poids?.let { ResultatParser.afficher(it) } ?: "—", "poids (kg)")
                    }
                    if (recents.size >= 2) {
                        Courbe(recents.map { PointMesure(it.date, (it.pas ?: 0).toDouble(), null, null) })
                    }
                }
            }

            if (recents.size >= 2 && recents.any { it.sommeilMin != null }) {
                item {
                    Carte("Sommeil (minutes)") {
                        Courbe(recents.map { PointMesure(it.date, (it.sommeilMin ?: 0).toDouble(), null, null) })
                    }
                }
            }

            if (recents.isNotEmpty()) {
                item {
                    Carte("Détail") {
                        EnteteDetail()
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                        recents.reversed().take(14).forEach { j ->
                            LigneJour(j)
                            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                        }
                        Text(
                            "Pas et sommeil : totaux de la journée. FC : fréquence cardiaque de repos. km : distance parcourue dans la journée.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun EnteteDetail() {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Spacer(Modifier.weight(0.9f))
        EnteteColonne(Icons.Outlined.DirectionsWalk, "Pas", 1.1f)
        EnteteColonne(Icons.Outlined.Bedtime, "Sommeil", 1.1f)
        EnteteColonne(Icons.Outlined.FavoriteBorder, "FC", 0.8f)
        EnteteColonne(Icons.Outlined.Straighten, "km", 1.0f)
    }
}

@Composable
private fun RowScope.EnteteColonne(icone: androidx.compose.ui.graphics.vector.ImageVector, libelle: String, poids: Float) {
    Column(
        Modifier.weight(poids),
        horizontalAlignment = Alignment.End
    ) {
        Icon(
            icone,
            contentDescription = libelle,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Text(
            libelle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LigneJour(j: Jour) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            ResultatParser.afficherDate(j.date).take(5),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(0.9f)
        )
        Valeur(j.pas?.toString(), 1.1f)
        Valeur(j.sommeilMin?.let { "${it / 60}h${"%02d".format(it % 60)}" }, 1.1f)
        Valeur(j.fcRepos?.toString(), 0.8f)
        Valeur(j.distanceM?.let { ResultatParser.afficher(it / 1000) }, 1.0f)
    }
}

@Composable
private fun RowScope.Valeur(texte: String?, poids: Float) {
    Text(
        texte ?: "—",
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.End,
        modifier = Modifier.weight(poids)
    )
}


/**
 * Ouvre Health Connect. Renvoie false quand aucune cible n'est installee.
 *
 * Verifier la resolution AVANT startActivity evite le "je clique et rien ne se
 * passe" : sans cible, startActivity leve une exception que le repli avalait,
 * et l'ecran restait identique.
 */
private fun ouvrirHealthConnect(ctx: android.content.Context): Boolean {
    val pm = ctx.packageManager
    val cibles = listOf(
        android.content.Intent("androidx.health.ACTION_HEALTH_CONNECT_SETTINGS"),
        android.content.Intent(
            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.parse("package:com.google.android.apps.healthdata")
        )
    )
    for (i in cibles) {
        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        val resolue = pm.resolveActivity(i, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
        if (resolue == null) continue
        if (runCatching { ctx.startActivity(i) }.isSuccess) return true
    }
    return false
}


/** Poids : dernière pesée, variation, courbe et saisie manuelle. */
@Composable
private fun CartePoids(vm: AppViewModel, recents: List<Jour>) {
    val ctx = LocalContext.current
    var saisie by remember { mutableStateOf(false) }
    val pesées = recents.mapNotNull { j -> j.poidsKg?.let { it to j.date } }
    val derniere = pesées.lastOrNull()
    val objectif = Prefs.poidsObjectif(ctx)
    val debut = pesées.firstOrNull()
    val variation = if (derniere != null && debut != null && derniere.second != debut.second) {
        derniere.first - debut.first
    } else null

    Carte("Poids") {
        if (derniere == null) {
            Text("Aucune pesée enregistrée.", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Ajoute une pesée à la main, ou synchronise Health Connect si tu as une balance connectée.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Statistique(
                    "${ResultatParser.afficher(derniere.first)} kg",
                    "le ${ResultatParser.afficherDate(derniere.second)}"
                )
                if (variation != null) {
                    val signe = if (variation > 0) "+" else ""
                    Statistique(
                        "$signe${ResultatParser.afficher(variation)} kg",
                        "sur 30 jours",
                        teinte = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            if (objectif != null) {
                val reste = derniere.first - objectif
                Text(
                    if (reste > 0) "Objectif ${ResultatParser.afficher(objectif)} kg : ${ResultatParser.afficher(reste)} kg à perdre"
                    else if (reste < 0) "Objectif ${ResultatParser.afficher(objectif)} kg : ${ResultatParser.afficher(-reste)} kg à reprendre"
                    else "Objectif atteint",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (pesées.size >= 2) {
                Courbe(pesées.map { PointMesure(it.second, it.first, null, null) })
            }
        }
        FilledTonalButton(onClick = { saisie = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Ajouter une pesée")
        }
    }

    if (saisie) {
        DialoguePesee(
            onFermer = { saisie = false },
            onValider = { date, kg ->
                vm.enregistrerPoids(date, kg)
                saisie = false
            }
        )
    }
}

@Composable
private fun DialoguePesee(onFermer: () -> Unit, onValider: (String, Double) -> Unit) {
    var poids by remember { mutableStateOf("") }
    var date by remember {
        mutableStateOf(LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")))
    }
    var erreur by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text("Nouvelle pesée") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = poids,
                    onValueChange = { v -> poids = v.filter { it.isDigit() || it == ',' || it == '.' } },
                    label = { Text("Poids (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Date (jj/mm/aaaa)") },
                    singleLine = true
                )
                if (erreur != null) {
                    Text(erreur!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val kg = poids.replace(',', '.').toDoubleOrNull()
                val jour = ResultatParser.versIso(date)
                when {
                    kg == null || kg !in 20.0..300.0 -> erreur = "Poids entre 20 et 300 kg attendu."
                    jour == null -> erreur = "Date au format jj/mm/aaaa."
                    else -> onValider(jour, kg)
                }
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } }
    )
}
