package com.fabrice.carnetsante.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabrice.carnetsante.data.VaccinActe
import com.fabrice.carnetsante.data.Vaccins
import com.fabrice.carnetsante.pdf.ResultatParser
import com.fabrice.carnetsante.util.Prefs
import java.time.LocalDate

/** Suivi des vaccinations de l'adulte, avec les règles du calendrier 2026. */
@Composable
fun VaccinsScreen(vm: AppViewModel) {
    val actes by vm.vaccins.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val age = Prefs.ageAnnees(ctx)
    var saisie by remember { mutableStateOf(false) }
    var vaccineChoisi by remember { mutableStateOf<String?>(null) }

    val statuts = Vaccins.tousLesStatuts(actes, age)
    val aFaire = statuts.filter {
        it.etat == Vaccins.Etat.RAPPEL_A_FAIRE ||
            it.etat == Vaccins.Etat.A_COMMENCER ||
            it.etat == Vaccins.Etat.RECOMMANDE_A_PARTIR_DE
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Vaccins", style = MaterialTheme.typography.headlineSmall)
                Text(
                    if (age != null) "$age ans" else "Renseigne ton année de naissance dans Réglages",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(onClick = { vaccineChoisi = null; saisie = true }) { Text("Ajouter") }
        }
        Spacer(Modifier.height(10.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (aFaire.isNotEmpty()) {
                item {
                    Carte("À faire") {
                        aFaire.forEach { st ->
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    vaccineChoisi = st.ref.code
                                    saisie = true
                                },
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(st.ref.nom, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                    Text(
                                        st.libelle + (st.echeance?.let { " · ${ResultatParser.afficherDate(it.toString())}" } ?: ""),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Carte("Tous les vaccins") {
                    statuts.forEach { st ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                vaccineChoisi = st.ref.code
                                saisie = true
                            }.padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(st.ref.nom, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    st.dernierActe?.let { "dernier : ${ResultatParser.afficherDate(it.date)}" }
                                        ?: st.ref.detail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                st.libelle,
                                style = MaterialTheme.typography.labelSmall,
                                color = when (st.etat) {
                                    Vaccins.Etat.RAPPEL_A_FAIRE, Vaccins.Etat.A_COMMENCER ->
                                        MaterialTheme.colorScheme.error
                                    Vaccins.Etat.A_JOUR -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }

            item {
                Carte("Recommandations") {
                    Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState())) {
                        Text(
                            "Source : ${Vaccins.SOURCE_NOM} (consultée le ${Vaccins.SOURCE_CONSULTEE.replace("-", "/")}). " +
                                "Ce calendrier est fixé par le ministère de la Santé ; l'ANSES rend des avis sur des vaccins précis, " +
                                "elle ne publie pas ce calendrier.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Vaccins.catalogue.forEach { ref ->
                            Text("• ${ref.nom}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(ref.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(6.dp))
                        }
                        Text(Vaccins.SOURCE_URL, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            if (actes.isNotEmpty()) {
                item {
                    Carte("Historique") {
                        actes.forEach { a ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${a.nom} · ${ResultatParser.afficherDate(a.date)}", style = MaterialTheme.typography.bodyMedium)
                                    if (a.note.isNotBlank()) {
                                        Text(a.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                IconButton(onClick = { vm.supprimerVaccin(a.id) }) {
                                    Icon(Icons.Outlined.Delete, "Supprimer")
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    if (saisie) {
        DialogueVaccin(
            codeInitial = vaccineChoisi,
            onFermer = { saisie = false },
            onValider = { code, nom, date, rappel, note ->
                vm.ajouterVaccin(code, nom, date, rappel, note)
                saisie = false
            }
        )
    }
}

@Composable
private fun DialogueVaccin(
    codeInitial: String?,
    onFermer: () -> Unit,
    onValider: (String, String, String, String?, String) -> Unit
) {
    var code by remember { mutableStateOf(codeInitial ?: Vaccins.catalogue.first().code) }
    var date by remember { mutableStateOf(LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))) }
    var note by remember { mutableStateOf("") }
    var erreur by remember { mutableStateOf<String?>(null) }
    val ref = Vaccins.ref(code) ?: Vaccins.catalogue.first()

    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text("Acte vaccinal") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Vaccin", style = MaterialTheme.typography.bodyMedium)
                Vaccins.catalogue.chunked(2).forEach { ligne ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ligne.forEach { r ->
                            FilterChip(
                                selected = code == r.code,
                                onClick = { code = r.code },
                                label = { Text(r.code) }
                            )
                        }
                    }
                }
                Text(ref.nom, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(ref.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Date de l'injection (jj/mm/aaaa)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (lot, lieu, facultatif)") },
                    singleLine = true
                )
                if (erreur != null) {
                    Text(erreur!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val iso = ResultatParser.versIso(date)
                if (iso == null) erreur = "Date au format jj/mm/aaaa."
                else onValider(ref.code, ref.nom, iso, null, note)
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } }
    )
}
