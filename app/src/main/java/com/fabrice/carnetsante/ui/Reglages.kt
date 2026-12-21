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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberCoroutineScope
import com.fabrice.carnetsante.BuildConfig
import com.fabrice.carnetsante.cephalees.export.ExportManager
import com.fabrice.carnetsante.cephalees.export.ExportManager.SauvegardeCephalees
import com.fabrice.carnetsante.cephalees.ui.CriseViewModel
import com.fabrice.carnetsante.cephalees.ui.DialogueRestauration
import com.fabrice.carnetsante.data.Sauvegarde
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import com.fabrice.carnetsante.security.Lock
import com.fabrice.carnetsante.update.AutoUpdater
import com.fabrice.carnetsante.update.UpdateManager
import com.fabrice.carnetsante.util.Prefs
import java.time.LocalDate
import com.fabrice.carnetsante.pdf.ResultatParser
import androidx.compose.material3.FilterChip

@Composable
fun ReglagesScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    var taille by remember { mutableStateOf(Prefs.taille(ctx).takeIf { it > 0 }?.toString() ?: "") }
    var objectif by remember {
        mutableStateOf(Prefs.poidsObjectif(ctx)?.let { ResultatParser.afficher(it) } ?: "")
    }
    var groupe by remember { mutableStateOf(Prefs.groupeSanguin(ctx)) }
    var naissance by remember {
        mutableStateOf(Prefs.anneeNaissance(ctx).takeIf { it > 1900 }?.toString() ?: "")
    }
    var dialoguePin by remember { mutableStateOf(false) }
    var aRestaurer by remember { mutableStateOf<SauvegardeCephalees?>(null) }
    var biométrie by remember { mutableStateOf(Lock.biometrieActive(ctx)) }
    val etatMaj by UpdateManager.state.collectAsStateWithLifecycle()

    val vmCephalees: CriseViewModel = viewModel()
    val portee = rememberCoroutineScope()
    val choisirImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) portee.launch {
            when (val type = Sauvegarde.classer(ctx, uri)) {
                is Sauvegarde.Type.Analyses -> vm.importerArchive(uri)
                is Sauvegarde.Type.Cephalees -> {
                    runCatching { ExportManager.lireJson(type.json) }
                        .onSuccess { aRestaurer = it }
                        .onFailure { vm.message = "Sauvegarde illisible : ${it.message}" }
                }
                is Sauvegarde.Type.Complete -> {
                    // Archive complète : les analyses s'ajoutent (dédoublonnées), les maux de
                    // tête passent par la confirmation de remplacement de l'historique.
                    if (type.analyses) vm.importerArchive(uri)
                    type.cephalees?.let { json ->
                        runCatching { ExportManager.lireJson(json) }
                            .onSuccess { aRestaurer = it }
                            .onFailure { vm.message = "Sauvegarde des maux de tête illisible : ${it.message}" }
                    }
                }
                Sauvegarde.Type.Inconnu -> vm.message =
                    "Fichier non reconnu : ni une sauvegarde d'analyses, ni une sauvegarde des maux de tête."
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Réglages", style = MaterialTheme.typography.displaySmall)
        Text(
            "Tout reste sur ce téléphone",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Carte("Profil") {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                OutlinedTextField(
                    value = taille,
                    onValueChange = { v ->
                        taille = v.filter { it.isDigit() }.take(3)
                        taille.toIntOrNull()?.let { if (it in 100..250) Prefs.definirTaille(ctx, it) }
                    },
                    label = { Text("Taille (cm)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                "Sert au calcul de l'IMC avec le poids lu depuis Garmin.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = objectif,
                onValueChange = { v ->
                    objectif = v.filter { it.isDigit() || it == ',' || it == '.' }
                    val kg = objectif.replace(',', '.').toDoubleOrNull()
                    if (kg != null && kg in 20.0..300.0) Prefs.definirPoidsObjectif(ctx, kg)
                    if (objectif.isBlank()) Prefs.definirPoidsObjectif(ctx, null)
                },
                label = { Text("Objectif de poids (kg, facultatif)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = naissance,
                onValueChange = { v ->
                    naissance = v.filter { it.isDigit() }.take(4)
                    naissance.toIntOrNull()?.let { if (it in 1900..LocalDate.now().year) Prefs.definirAnneeNaissance(ctx, it) }
                },
                label = { Text("Année de naissance (pour les rappels par âge)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Groupe sanguin", style = MaterialTheme.typography.bodyMedium)
            val groupes = listOf("A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-")
            groupes.chunked(4).forEach { ligne ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ligne.forEach { g ->
                        FilterChip(
                            selected = groupe == g,
                            onClick = {
                                groupe = if (groupe == g) "" else g
                                Prefs.definirGroupeSanguin(ctx, groupe)
                            },
                            label = { Text(g) }
                        )
                    }
                }
            }
        }

        Carte("Sécurité") {
            val pinActif = Lock.pinDefini(ctx)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(if (pinActif) "Code PIN activé" else "Aucun code", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (pinActif) "L'app se reverrouille en arrière-plan."
                        else "Protège l'accès aux données de santé.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (pinActif) {
                    TextButton(onClick = {
                        Lock.supprimerPin(ctx)
                        biométrie = false
                        dialoguePin = false
                    }) { Text("Retirer") }
                } else {
                    Button(onClick = { dialoguePin = true }) { Text("Définir") }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Déverrouillage par empreinte", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Utilise l'empreinte du téléphone à la place du code.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = biométrie,
                    enabled = Lock.pinDefini(ctx),
                    onCheckedChange = {
                        biométrie = it
                        Lock.reglerBiometrie(ctx, it)
                    }
                )
            }
        }

        Carte("Données") {
            Button(
                onClick = { vm.exporterArchive { f -> partager(ctx, f, "application/zip", "Sauvegarde Carnet Santé") } },
                modifier = Modifier.fillMaxWidth(),
                enabled = !vm.occupe
            ) { Text("Exporter la sauvegarde (ZIP)") }
            Text(
                "Contient la base (JSON), les PDF d'origine et un CSV des analyses.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FilledTonalButton(
                onClick = { vm.exporterCsv { f -> partager(ctx, f, "text/csv", "Analyses CSV") } },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Exporter le CSV pour le médecin") }
            OutlinedButton(
                onClick = { choisirImport.launch(arrayOf("application/zip", "application/json", "*/*")) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Importer une sauvegarde") }
            Text(
                "Reconnaît la sauvegarde du carnet (ZIP) comme celle des maux de tête (JSON). L'import ajoute ce qui manque.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Carte("Mise à jour") {
            Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge)
            when (val e = etatMaj) {
                is UpdateManager.State.Available -> Text(
                    "Version ${e.version} disponible.",
                    color = MaterialTheme.colorScheme.primary
                )
                is UpdateManager.State.Downloading -> Text("Téléchargement… ${(e.progress * 100).toInt()} %")
                is UpdateManager.State.ReadyToInstall -> Text(
                    "Version ${e.version} prête.",
                    color = MaterialTheme.colorScheme.primary
                )
                is UpdateManager.State.UpToDate -> Text(
                    "À jour.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                is UpdateManager.State.Failed -> Text(
                    "Vérification impossible : ${e.detail ?: "réseau"}",
                    color = MaterialTheme.colorScheme.error
                )
                else -> Text(
                    "Mise à jour automatique depuis GitHub.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(
                    onClick = { UpdateManager.checkNow(ctx) },
                    modifier = Modifier.weight(1f)
                ) { Text("Vérifier") }
                when (val e = etatMaj) {
                    is UpdateManager.State.Available -> Button(
                        onClick = { UpdateManager.download(ctx) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Télécharger") }
                    is UpdateManager.State.ReadyToInstall -> Button(
                        onClick = {
                            AutoUpdater.install(ctx, e.file)
                            vm.message = "Écran d'installation ouvert. Si rien ne s'affiche, autorise « Installer des applis inconnues » pour Carnet Santé."
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Installer") }
                    else -> {}
                }
            }
            (etatMaj as? UpdateManager.State.Available)?.let { e ->
                TextButton(onClick = {
                    Prefs.ignorerVersion(ctx, e.version)
                    UpdateManager.dismiss()
                    vm.message = "Version ${e.version} ignorée."
                }) { Text("Ignorer cette version") }
            }
        }

        Carte("Rapport de plantage") {
            val dossier = java.io.File(ctx.filesDir, "export")
            val fichier = java.io.File(dossier, "dernier-plantage.txt")
            Text(
                if (fichier.exists()) "Un plantage a été enregistré sur ce téléphone."
                else "Aucun plantage enregistré.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (fichier.exists()) {
                OutlinedButton(
                    onClick = { partager(ctx, fichier, "text/plain", "Rapport de plantage Carnet Santé") },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Envoyer le rapport") }
            }
        }

        Carte("À propos") {
            Text(
                "Carnet Santé ${BuildConfig.VERSION_NAME} · données de santé conservées sur l'appareil, aucun compte, aucun envoi. " +
                    "Les repères affichés ne constituent pas un diagnostic : seul un médecin interprète un résultat.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(24.dp))
    }

    if (dialoguePin) {
        DialoguePin(
            onFermer = { dialoguePin = false },
            onValider = { pin ->
                Lock.definirPin(ctx, pin)
                dialoguePin = false
            }
        )
    }

    DialogueRestauration(
        sauvegarde = aRestaurer,
        crisesActuelles = vmCephalees.crises.value.size,
        addictionsActuelles = vmCephalees.addictions.value.size,
        onAnnuler = { aRestaurer = null },
        onConfirmer = { sauvegarde ->
            aRestaurer = null
            vmCephalees.restaurer(sauvegarde) { ok ->
                vm.message = if (ok) {
                    "Sauvegarde des maux de tête restaurée : ${sauvegarde.crises.size} crises."
                } else {
                    "Restauration des maux de tête impossible (voir l'onglet Suivi)."
                }
            }
        },
    )

    LaunchedEffect(Unit) { vm.verifierHealthConnect() }
}

@Composable
private fun DialoguePin(onFermer: () -> Unit, onValider: (String) -> Unit) {
    var premier by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var erreur by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text("Code PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = premier,
                    onValueChange = { premier = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("Code (6 chiffres)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
                OutlinedTextField(
                    value = second,
                    onValueChange = { second = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("Confirmer le code") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
                if (erreur != null) {
                    Text(erreur!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    !Lock.pinValide(premier) -> erreur = "6 chiffres attendus."
                    premier != second -> erreur = "Les deux codes diffèrent."
                    else -> onValider(premier)
                }
            }) { Text("Activer") }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } }
    )
}
