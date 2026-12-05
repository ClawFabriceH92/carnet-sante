package com.fabrice.carnetsante.cephalees.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fabrice.carnetsante.cephalees.export.ExportManager

private val SOUS_ONGLETS = listOf("Saisir", "Historique", "Stats", "Addictions", "Export")

/**
 * Suivi des maux de tête, repris de l'app « Suivi des maux de tête » v1.2.0 et
 * intégré comme module : les données vivent dans leur propre base
 * (maux-de-tete.db), l'écran partage le thème et la navigation du carnet.
 */
@Composable
fun RacineCephalees(vm: CriseViewModel = viewModel()) {
    val crises by vm.crises.collectAsState()
    val enCours by vm.enCours.collectAsState()
    val addictions by vm.addictions.collectAsState()
    val rechutes by vm.rechutes.collectAsState()
    var onglet by remember { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    val contexte = LocalContext.current

    LaunchedEffect(vm.message) {
        val texte = vm.message
        if (texte != null) {
            snackbar.showSnackbar(texte)
            vm.effacerMessage()
        }
    }

    LaunchedEffect(vm.partage) {
        vm.partage?.let { fichier ->
            ExportManager.partager(contexte, fichier.fichier, ExportManager.mimeDe(fichier.nom), fichier.nom)
            vm.consommerPartage()
        }
    }

    LaunchedEffect(crises.size) {
        if (vm.sauvegardeAutoDue()) {
            vm.exporter(Sortie.JSON, partager = false)
            vm.marquerSauvegarde()
        }
    }

    Box(Modifier.fillMaxSize()) {
        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
            ScrollableTabRow(
                selectedTabIndex = onglet,
                containerColor = MaterialTheme.colorScheme.background,
                edgePadding = 12.dp,
                divider = {}
            ) {
                SOUS_ONGLETS.forEachIndexed { i, libelle ->
                    Tab(
                        selected = onglet == i,
                        onClick = { onglet = i },
                        text = { Text(libelle) }
                    )
                }
            }
            Box(Modifier.fillMaxSize()) {
                when (onglet) {
                    0 -> EcranSaisie(
                        vm = vm,
                        criseEnCours = enCours,
                        nombreCrises = crises.size,
                        onVoirHistorique = { onglet = 1 }
                    )
                    1 -> EcranHistorique(
                        vm = vm,
                        crises = crises,
                        onEditer = { crise ->
                            vm.editer(crise)
                            onglet = 0
                        }
                    )
                    2 -> EcranStats(crises)
                    3 -> EcranAddictions(vm = vm, addictions = addictions, rechutes = rechutes)
                    else -> EcranExport(vm, crises)
                }
            }
        }
        SnackbarHost(snackbar, Modifier.padding(top = 8.dp))
    }
}
