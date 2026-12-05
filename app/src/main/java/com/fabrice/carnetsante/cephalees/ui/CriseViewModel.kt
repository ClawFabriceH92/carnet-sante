package com.fabrice.carnetsante.cephalees.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fabrice.carnetsante.cephalees.data.Addiction
import com.fabrice.carnetsante.cephalees.data.AppDb
import com.fabrice.carnetsante.cephalees.data.Rechute
import com.fabrice.carnetsante.cephalees.data.Crise
import com.fabrice.carnetsante.cephalees.data.Reglages
import com.fabrice.carnetsante.cephalees.data.Stats
import com.fabrice.carnetsante.cephalees.export.ExportManager
import com.fabrice.carnetsante.cephalees.export.FichierExport
import com.fabrice.carnetsante.cephalees.sync.Rappels
import com.fabrice.carnetsante.cephalees.util.Diag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Sortie { CSV, JSON, PDF }

class CriseViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = AppDb.get(application).dao()
    private val daoAddictions = AppDb.get(application).addictions()
    val reglages = Reglages(application)

    val crises: StateFlow<List<Crise>> = dao.toutes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val enCours: StateFlow<Crise?> = dao.enCours()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // ------------------------------------------------------------ addictions

    val addictions: StateFlow<List<Addiction>> = daoAddictions.toutes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val rechutes: StateFlow<List<Rechute>> = daoAddictions.rechutes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun ajouterAddiction(nom: String) {
        val propre = nom.trim()
        if (propre.isEmpty()) return
        viewModelScope.launch {
            daoAddictions.ajouter(Addiction(nom = propre, ordre = addictions.value.size))
            message = "Addiction ajoutée : $propre"
        }
    }

    fun supprimerAddiction(addiction: Addiction) {
        viewModelScope.launch {
            daoAddictions.supprimerRechutesDe(addiction.id)
            daoAddictions.supprimer(addiction.id)
            message = "${addiction.nom} supprimée"
        }
    }

    /** Enregistre « ça s'est reproduit » [nombre] fois, maintenant. */
    fun enregistrerRechute(addiction: Addiction, nombre: Int, note: String) {
        val quantite = nombre.coerceIn(1, 999)
        viewModelScope.launch {
            daoAddictions.ajouterRechute(
                Rechute(
                    addictionId = addiction.id,
                    horodatage = System.currentTimeMillis(),
                    nombre = quantite,
                    note = note.trim(),
                ),
            )
            message = if (quantite == 1) {
                "Noté pour ${addiction.nom}"
            } else {
                "Noté : $quantite fois pour ${addiction.nom}"
            }
        }
    }

    fun supprimerRechute(rechute: Rechute) {
        viewModelScope.launch { daoAddictions.supprimerRechute(rechute.id) }
    }

    var formulaire by mutableStateOf(Formulaire())
        private set

    var message by mutableStateOf<String?>(null)
    var partage by mutableStateOf<FichierExport?>(null)
        private set

    var fichierSauvegarde by mutableStateOf<FichierExport?>(null)
        private set

    val enModification: Boolean get() = formulaire.id != null

    // ------------------------------------------------------------ saisie

    fun modifier(bloc: (Formulaire) -> Formulaire) {
        formulaire = bloc(formulaire)
    }

    fun editer(crise: Crise) {
        formulaire = Formulaire.depuis(crise)
    }

    fun reinitialiser() {
        formulaire = Formulaire()
    }

    fun annulerEdition() {
        formulaire = Formulaire()
    }

    fun enregistrer(onFini: () -> Unit = {}) {
        val f = formulaire
        viewModelScope.launch {
            if (f.id != null) {
                val existante = crises.value.firstOrNull { it.id == f.id }
                val crise = f.versCrise(creeLe = existante?.creeLe ?: System.currentTimeMillis())
                dao.mettreAJour(crise)
                if (f.enCours) Rappels.programmer(getApplication(), crise.id)
                else Rappels.annuler(getApplication(), crise.id)
                message = "Crise mise à jour"
            } else {
                val id = dao.inserer(f.versCrise())
                // Crise ouverte : on demande le lendemain si elle est terminée.
                if (f.enCours) Rappels.programmer(getApplication(), id)
                message = "Crise enregistrée · ${f.dureeHeures} h"
            }
            formulaire = Formulaire()
            onFini()
        }
    }

    /** Un seul tap : la crise démarre maintenant, à l'heure pleine courante. */
    fun demarrerMaintenant() {
        val maintenant = System.currentTimeMillis()
        viewModelScope.launch {
            val id = dao.inserer(
                Crise(
                    debutLe = maintenant - (maintenant % 3_600_000L),
                    finLe = null,
                    niveau = 5,
                    sommeil = com.fabrice.carnetsante.cephalees.data.Referentiels.SOMMEIL_MOYEN,
                ),
            )
            Rappels.programmer(getApplication(), id)
            message = "Crise démarrée · rappel demain matin"
        }
    }

    fun cloturer(crise: Crise) {
        viewModelScope.launch {
            dao.mettreAJour(crise.copy(finLe = System.currentTimeMillis()))
            Rappels.annuler(getApplication(), crise.id)
            message = "Crise clôturée"
        }
    }

    fun supprimer(crise: Crise, onFini: () -> Unit = {}) {
        viewModelScope.launch {
            Rappels.annuler(getApplication(), crise.id)
            dao.supprimer(crise.id)
            message = "Crise supprimée"
            onFini()
        }
    }

    fun effacerMessage() {
        message = null
    }

    fun consommerPartage() {
        partage = null
    }

    // ----------------------------------------------------------- exports

    fun exporter(sortie: Sortie, partager: Boolean = true) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val liste = crises.value
            if (liste.isEmpty()) {
                message = "Aucune crise à exporter"
                return@launch
            }
            val resultat = withContext(Dispatchers.IO) {
                runCatching {
                    when (sortie) {
                        Sortie.CSV -> ExportManager.csv(app, liste)
                        Sortie.JSON -> ExportManager.json(app, liste)
                        Sortie.PDF -> ExportManager.pdf(app, liste, Stats.bilan(liste))
                    }
                }
            }
            resultat.onSuccess {
                fichierSauvegarde = it
                // Une sauvegarde automatique ne doit pas ouvrir le sélecteur de partage.
                if (partager) partage = it
                Diag.record("export", "${it.nom} (${it.description})")
            }.onFailure {
                Diag.record("export", it)
                message = "Export impossible : ${it.message}"
            }
        }
    }

    /** Vrai si une sauvegarde automatique mensuelle est due. */
    fun sauvegardeAutoDue(): Boolean {
        if (!reglages.sauvegardeAutomatique) return false
        val dernier = reglages.derniereSauvegarde
        if (dernier == 0L) return crises.value.isNotEmpty()
        val mois = 30L * 24 * 3600 * 1000
        return System.currentTimeMillis() - dernier > mois && crises.value.isNotEmpty()
    }

    fun marquerSauvegarde() {
        reglages.derniereSauvegarde = System.currentTimeMillis()
    }

    fun restaurer(texte: String) {
        viewModelScope.launch {
            val resultat = runCatching { ExportManager.lireJson(texte) }
            resultat.onSuccess { liste ->
                withContext(Dispatchers.IO) {
                    Rappels.annulerTout(getApplication())
                    dao.toutSupprimer()
                    dao.insererTout(liste.map { it.copy(id = 0) })
                }
                // Une crise encore ouverte dans la sauvegarde doit retrouver son rappel.
                dao.toutesMaintenant().firstOrNull { it.finLe == null }?.let { ouverte ->
                    Rappels.programmer(getApplication(), ouverte.id)
                }
                message = "Sauvegarde restaurée · ${liste.size} crises"
                Diag.record("restauration", "${liste.size} crises")
            }.onFailure {
                message = "Restauration impossible : ${it.message}"
                Diag.record("restauration", it)
            }
        }
    }
}
