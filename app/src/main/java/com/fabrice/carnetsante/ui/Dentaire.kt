package com.fabrice.carnetsante.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabrice.carnetsante.pdf.ResultatParser
import java.time.LocalDate

private val TYPES = listOf("Contrôle", "Détartrage", "Carie", "Dévitalisation", "Couronne", "Extraction", "Implant", "Blanchiment")

/** Numérotation FDI : 4 quadrants de 8 dents, de 18 à 48. */
private val DENTS: List<String> = buildList {
    for (quadrant in listOf(1, 2, 3, 4)) {
        for (d in 1..8) add("$quadrant$d")
    }
}

@Composable
fun DentaireScreen(vm: AppViewModel) {
    val actes by vm.actes.collectAsStateWithLifecycle()
    var saisie by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Dentaire", style = MaterialTheme.typography.displaySmall)
                val prochain = actes.mapNotNull { it.prochainControle }.maxOrNull()
                Text(
                    prochain?.let { "Prochain contrôle : ${ResultatParser.afficherDate(it)}" }
                        ?: "Aucun contrôle planifié",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(onClick = { saisie = true }) { Text("Ajouter") }
        }
        Spacer(Modifier.height(14.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { SchemaDents(actes.map { it.dent }.toSet()) }
            if (actes.isEmpty()) {
                item {
                    Carte {
                        Text("Aucun acte enregistré", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Note les soins, les contrôles et la date du prochain rendez-vous. " +
                                "Le schéma montre les dents déjà traitées.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            items(actes, key = { it.id }) { a ->
                Carte {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text("Dent ${a.dent} · ${a.type}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                ResultatParser.afficherDate(a.date),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (a.note.isNotBlank()) {
                                Text(a.note, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        IconButton(onClick = { vm.supprimerActe(a.id) }) {
                            Icon(Icons.Outlined.Delete, "Supprimer")
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    if (saisie) {
        DialogueActe(
            onFermer = { saisie = false },
            onValider = { dent, type, date, note, prochain ->
                vm.ajouterActe(dent, type, date, note, prochain)
                saisie = false
            }
        )
    }
}

@Composable
private fun SchemaDents(soignees: Set<String>) {
    Carte("Schéma") {
        for (quadrant in listOf(1, 2, 3, 4)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (d in 1..8) {
                    val numero = "$quadrant$d"
                    val actif = numero in soignees
                    Box(
                        Modifier
                            .weight(1f)
                            .height(34.dp)
                            .background(
                                if (actif) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                RoundedCornerShape(7.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            numero,
                            fontSize = 11.sp,
                            color = if (actif) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.height(5.dp))
        }
    }
}

@Composable
private fun DialogueActe(
    onFermer: () -> Unit,
    onValider: (String, String, String, String, String?) -> Unit
) {
    var dent by remember { mutableStateOf("16") }
    var type by remember { mutableStateOf(TYPES.first()) }
    var date by remember { mutableStateOf(LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))) }
    var note by remember { mutableStateOf("") }
    var prochain by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text("Nouvel acte") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = dent, onValueChange = { dent = it.filter { c -> c.isDigit() }.take(2) },
                    label = { Text("Dent (FDI, ex. 16)") }, singleLine = true
                )
                OutlinedTextField(
                    value = date, onValueChange = { date = it },
                    label = { Text("Date (jj/mm/aaaa)") }, singleLine = true
                )
                Text("Type d'acte", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TYPES.take(4).forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TYPES.drop(4).forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t) })
                    }
                }
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("Note (facultatif)") }, minLines = 2
                )
                OutlinedTextField(
                    value = prochain, onValueChange = { prochain = it },
                    label = { Text("Prochain contrôle jj/mm/aaaa (facultatif)") }, singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val dateIso = ResultatParser.versIso(date) ?: LocalDate.now().toString()
                val prochainIso = if (prochain.isBlank()) null else ResultatParser.versIso(prochain)
                onValider(dent.ifBlank { "—" }, type, dateIso, note, prochainIso)
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } }
    )
}
