package com.fabrice.carnetsante.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fabrice.carnetsante.cephalees.ui.RacineCephalees
import com.fabrice.carnetsante.security.Lock
import com.fabrice.carnetsante.update.UpdateManager
import com.fabrice.carnetsante.util.Prefs

@Composable
fun Racine() {
    val contexte = LocalContext.current
    // Volontairement non sauvegardé : après une mort de processus, l'état restauré
    // ne doit jamais rouvrir l'app sans PIN. ON_STOP repasse à false, mais Android
    // appelle onSaveInstanceState avant onStop.
    var deverrouille by remember { mutableStateOf(!Lock.pinDefini(contexte)) }
    val proprietaire = LocalLifecycleOwner.current

    // Verrouillage automatique dès que l'app passe en arrière-plan.
    DisposableEffect(proprietaire) {
        val observateur = LifecycleEventObserver { _, evenement ->
            if (evenement == Lifecycle.Event.ON_STOP && Lock.pinDefini(contexte)) {
                deverrouille = false
            }
        }
        proprietaire.lifecycle.addObserver(observateur)
        onDispose { proprietaire.lifecycle.removeObserver(observateur) }
    }

    if (!deverrouille) {
        Verrou(onDeverrouille = { deverrouille = true })
    } else {
        CarnetNav()
    }
}

private data class Onglet(val titre: String, val icone: ImageVector)

@Composable
private fun CarnetNav() {
    val vm: AppViewModel = viewModel()
    val contexte = LocalContext.current
    var onglet by rememberSaveable { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(vm.message) {
        vm.message?.let {
            snackbar.showSnackbar(it)
            vm.oublierMessage()
        }
    }

    // Vérification de mise à jour au lancement (au plus une fois par heure).
    LaunchedEffect(Unit) {
        UpdateManager.checkAtLaunch(contexte, Prefs.versionIgnoree(contexte))
    }

    val onglets = listOf(
        Onglet("Accueil", Icons.Outlined.Home),
        Onglet("Analyses", Icons.Outlined.Science),
        Onglet("Santé", Icons.Outlined.MonitorHeart),
        Onglet("Suivi", Icons.Outlined.MedicalServices),
        Onglet("Réglages", Icons.Outlined.Settings)
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface) {
                onglets.forEachIndexed { i, o ->
                    NavigationBarItem(
                        selected = onglet == i,
                        onClick = { onglet = i },
                        icon = { Icon(o.icone, o.titre) },
                        label = { Text(o.titre) }
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (onglet) {
                0 -> AccueilScreen(vm) { onglet = it }
                1 -> AnalysesScreen(vm)
                2 -> SanteScreen(vm)
                3 -> SuiviScreen(vm)
                else -> ReglagesScreen(vm)
            }
        }
    }
}


/** Onglet Suivi : deux sous-onglets, le dentaire et les maux de tête. */
@Composable
private fun SuiviScreen(vm: AppViewModel) {
    var sousOnglet by rememberSaveable { mutableIntStateOf(0) }
    // Le même ViewModel sert Maux de tête et Addictions : création et rechutes
    // se répondent immédiatement d'un onglet à l'autre.
    val vmCephalees: com.fabrice.carnetsante.cephalees.ui.CriseViewModel = viewModel()
    Column(Modifier.fillMaxSize()) {
        androidx.compose.material3.ScrollableTabRow(
            selectedTabIndex = sousOnglet,
            containerColor = androidx.compose.material3.MaterialTheme.colorScheme.background,
            edgePadding = 8.dp,
            divider = {}
        ) {
            androidx.compose.material3.Tab(
                selected = sousOnglet == 0,
                onClick = { sousOnglet = 0 },
                text = { Text("Dentaire") }
            )
            androidx.compose.material3.Tab(
                selected = sousOnglet == 1,
                onClick = { sousOnglet = 1 },
                text = { Text("Maux de tête") }
            )
            androidx.compose.material3.Tab(
                selected = sousOnglet == 2,
                onClick = { sousOnglet = 2 },
                text = { Text("Addictions") }
            )
            androidx.compose.material3.Tab(
                selected = sousOnglet == 3,
                onClick = { sousOnglet = 3 },
                text = { Text("Vaccins") }
            )
        }
        when (sousOnglet) {
            0 -> Box(Modifier.padding(top = 4.dp)) { DentaireScreen(vm) }
            1 -> RacineCephalees(vmCephalees)
            2 -> {
                val addictions by vmCephalees.addictions.collectAsStateWithLifecycle()
                val rechutes by vmCephalees.rechutes.collectAsStateWithLifecycle()
                com.fabrice.carnetsante.cephalees.ui.EcranAddictions(
                    vm = vmCephalees,
                    addictions = addictions,
                    rechutes = rechutes
                )
            }
            else -> VaccinsScreen(vm)
        }
    }
}
