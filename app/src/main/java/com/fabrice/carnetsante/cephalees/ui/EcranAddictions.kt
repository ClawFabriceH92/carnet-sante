package com.fabrice.carnetsante.cephalees.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fabrice.carnetsante.cephalees.data.Addiction
import com.fabrice.carnetsante.cephalees.data.Rechute
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val JOUR_COURT = DateTimeFormatter.ofPattern("d MMM", Locale.FRANCE)

/** Addictions proposées d'un geste à la création, il peut aussi taper un nom libre. */
private val SUGGESTIONS = listOf("Jeux d'argent", "Jeux vidéo", "Écrans", "Sucre", "Tabac", "Alcool")

/**
 * Écran « Addictions » : pour chaque addiction suivie, le nombre de rechutes du
 * mois, la date de la dernière et un bouton « Ça s'est reproduit » qui demande
 * combien de fois. Les addictions sont libres : antalgiques au départ, puis ce
 * que l'utilisateur ajoute.
 */
@Composable
fun EcranAddictions(
    vm: CriseViewModel,
    addictions: List<Addiction>,
    rechutes: List<Rechute>,
) {
    var dialogueRechute by remember { mutableStateOf<Addiction?>(null) }
    var dialogueAjout by remember { mutableStateOf(false) }
    var dialogueDetail by remember { mutableStateOf<Addiction?>(null) }
    var dialogueSuppression by remember { mutableStateOf<Addiction?>(null) }

    val moi = LocalDate.now()
    val debutMois = moi.withDayOfMonth(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Addictions", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(
            "Note simplement quand ça se reproduit et combien de fois. " +
                "Tout reste sur le téléphone, rien n'est envoyé.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
        )

        if (addictions.isEmpty()) {
            Section(titre = "Aucune addiction suivie") {
                Text(
                    "Ajoute celles que tu veux surveiller : antalgiques, jeux, écrans…",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        addictions.forEach { addiction ->
            val sesRechutes = rechutes.filter { it.addictionId == addiction.id }
            val ceMois = sesRechutes.filter { it.horodatage >= debutMois }.sumOf { it.nombre }
            val total = sesRechutes.sumOf { it.nombre }
            val derniere = sesRechutes.firstOrNull()

            Section(titre = addiction.nom) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (ceMois == 0) "Aucune rechute ce mois-ci" else "$ceMois fois ce mois-ci",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (ceMois > 0) FontWeight.SemiBold else FontWeight.Normal,
                        )
                        Text(
                            when {
                                derniere == null -> "Jamais notée"
                                else -> "Dernière fois : ${libelleDate(derniere.horodatage)}" +
                                    if (derniere.nombre > 1) " · ${derniere.nombre} fois" else ""
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                        if (total > 0) {
                            Text(
                                "Total depuis le début : $total",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                BoutonPrincipal(texte = "Ça s'est reproduit") { dialogueRechute = addiction }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    BoutonSecondaire("Détail", Modifier.weight(1f)) { dialogueDetail = addiction }
                    BoutonSecondaire(
                        "Supprimer",
                        Modifier.weight(1f),
                        couleur = MaterialTheme.colorScheme.error,
                    ) { dialogueSuppression = addiction }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        BoutonSecondaire("+ Ajouter une addiction") { dialogueAjout = true }
        Spacer(Modifier.height(20.dp))
    }

    dialogueRechute?.let { addiction ->
        DialogueRechute(
            addiction = addiction,
            onValider = { nombre, note ->
                vm.enregistrerRechute(addiction, nombre, note)
                dialogueRechute = null
            },
            onFermer = { dialogueRechute = null },
        )
    }

    if (dialogueAjout) {
        DialogueAjout(
            existantes = addictions.map { it.nom.lowercase() },
            onValider = { nom ->
                vm.ajouterAddiction(nom)
                dialogueAjout = false
            },
            onFermer = { dialogueAjout = false },
        )
    }

    dialogueDetail?.let { addiction ->
        DialogueDetail(
            addiction = addiction,
            rechutes = rechutes.filter { it.addictionId == addiction.id },
            onSupprimer = { vm.supprimerRechute(it) },
            onFermer = { dialogueDetail = null },
        )
    }

    dialogueSuppression?.let { addiction ->
        AlertDialog(
            onDismissRequest = { dialogueSuppression = null },
            title = { Text("Supprimer ${addiction.nom} ?") },
            text = { Text("Les rechutes enregistrées pour cette addiction seront aussi effacées.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.supprimerAddiction(addiction)
                    dialogueSuppression = null
                }) { Text("Supprimer") }
            },
            dismissButton = {
                TextButton(onClick = { dialogueSuppression = null }) { Text("Annuler") }
            },
        )
    }
}

/** « Ça s'est reproduit » : combien de fois, avec une note facultative. */
@Composable
private fun DialogueRechute(
    addiction: Addiction,
    onValider: (Int, String) -> Unit,
    onFermer: () -> Unit,
) {
    var nombre by remember { mutableStateOf(1) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text(addiction.nom) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Combien de fois ?", style = MaterialTheme.typography.bodyMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { nombre = (nombre - 1).coerceAtLeast(1) }) {
                        Text("−", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(
                        value = nombre.toString(),
                        onValueChange = { saisie ->
                            nombre = saisie.filter { it.isDigit() }.take(3).toIntOrNull() ?: 1
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.width(90.dp),
                    )
                    TextButton(onClick = { nombre = (nombre + 1).coerceAtMost(999) }) {
                        Text("+", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text("Note (facultatif)") },
                    placeholder = { Text("ce qui s'est passé, l'envie, le contexte…") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onValider(nombre, note) }) { Text("Enregistrer") } },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } },
    )
}

/** Création d'une addiction, avec des suggestions en un geste. */
@Composable
private fun DialogueAjout(
    existantes: List<String>,
    onValider: (String) -> Unit,
    onFermer: () -> Unit,
) {
    var nom by remember { mutableStateOf("") }
    val dejaLa = existantes.contains(nom.trim().lowercase())

    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text("Ajouter une addiction") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nom,
                    onValueChange = { nom = it.take(40) },
                    label = { Text("Nom") },
                    placeholder = { Text("jeux d'argent, sucre, écrans…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (dejaLa) {
                    Text(
                        "Cette addiction existe déjà.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Text("Suggestions", style = MaterialTheme.typography.labelMedium)
                SUGGESTIONS.filterNot { existantes.contains(it.lowercase()) }.forEach { suggestion ->
                    TextButton(
                        onClick = { onValider(suggestion) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("+ $suggestion", modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onValider(nom) },
                enabled = nom.trim().isNotEmpty() && !dejaLa,
            ) { Text("Ajouter") }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } },
    )
}

/** Historique d'une addiction, avec suppression ligne par ligne. */
@Composable
private fun DialogueDetail(
    addiction: Addiction,
    rechutes: List<Rechute>,
    onSupprimer: (Rechute) -> Unit,
    onFermer: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text(addiction.nom) },
        text = {
            if (rechutes.isEmpty()) {
                Text("Aucune rechute enregistrée.", style = MaterialTheme.typography.bodyMedium)
            } else {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "${rechutes.sumOf { it.nombre }} au total, sur ${rechutes.size} " +
                            if (rechutes.size > 1) "saisies" else "saisie",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                    rechutes.take(60).forEach { rechute ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                                Text(
                                    libelleDate(rechute.horodatage) +
                                        if (rechute.nombre > 1) " · ${rechute.nombre} fois" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                if (rechute.note.isNotBlank()) {
                                    Text(
                                        rechute.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.outline,
                                    )
                                }
                            }
                            TextButton(onClick = { onSupprimer(rechute) }) { Text("×") }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onFermer) { Text("Fermer") } },
    )
}

/** « aujourd'hui 14:20 », « hier 21:05 », sinon « 3 déc. 14:20 ». */
private fun libelleDate(ms: Long): String {
    val zone = ZoneId.systemDefault()
    val moment = Instant.ofEpochMilli(ms).atZone(zone)
    val heure = "%02d:%02d".format(moment.hour, moment.minute)
    val jour = moment.toLocalDate()
    val aujourdhui = LocalDate.now(zone)
    return when (jour) {
        aujourdhui -> "aujourd'hui $heure"
        aujourdhui.minusDays(1) -> "hier $heure"
        else -> "${jour.format(JOUR_COURT)} $heure"
    }
}
