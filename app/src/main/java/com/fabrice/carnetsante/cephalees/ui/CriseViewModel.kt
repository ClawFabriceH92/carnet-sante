package com.fabrice.carnetsante.cephalees.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.fabrice.carnetsante.cephalees.data.Addiction
import com.fabrice.carnetsante.cephalees.data.AppDb
import com.fabrice.carnetsante.cephalees.data.Rechute
import com.fabrice.carnetsante.cephalees.data.Crise
import com.fabrice.carnetsante.cephalees.data.Reglages
import com.fabrice.carnetsante.cephalees.data.Stats
import com.fabrice.carnetsante.cephalees.export.ExportManager
import com.fabrice.carnetsante.cephalees.export.ExportManager.SauvegardeCephalees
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
                if (f.enCours && dao.toutesMaintenant().any { it.finLe == null }) {
                    message = "Une crise est déjà en cours : clôture-la avant d'en démarrer une autre."
                    return@launch
                }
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
            // Deux taps rapides ne doivent pas laisser deux crises ouvertes : la
            // seconde ne serait plus affichée et ne pourrait jamais être clôturée.
            if (dao.toutesMaintenant().any { it.finLe == null }) {
                message = "Une crise est déjà en cours."
                return@launch
            }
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

    fun exporter(sortie: Sortie, partager: Boolean = true, onSucces: () -> Unit = {}) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val liste = crises.value
            if (sortie != Sortie.JSON && liste.isEmpty()) {
                message = "Aucune crise à exporter"
                return@launch
            }
            val resultat = withContext(Dispatchers.IO) {
                runCatching {
                    when (sortie) {
                        Sortie.CSV -> ExportManager.csv(app, liste)
                        Sortie.PDF -> ExportManager.pdf(app, liste, Stats.bilan(liste))
                        Sortie.JSON -> {
                            // Les Flow d'addictions ne sont collectés que par l'onglet
                            // Addictions : on relit la base pour que « sauvegarde
                            // complète » le soit vraiment.
                            val crises = dao.toutesMaintenant()
                            val addictions = daoAddictions.toutesMaintenant()
                            val rechutes = daoAddictions.rechutesMaintenant()
                            if (crises.isEmpty() && addictions.isEmpty()) {
                                error("Aucune donnée à exporter")
                            }
                            ExportManager.json(app, crises, addictions, rechutes)
                        }
                    }
                }
            }
            resultat.onSuccess {
                fichierSauvegarde = it
                // Une sauvegarde automatique ne doit pas ouvrir le sélecteur de partage.
                if (partager) partage = it
                Diag.record("export", "${it.nom} (${it.description})")
                onSucces()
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

    /**
     * Remplace l'historique par [sauvegarde]. L'appelant doit avoir demandé
     * confirmation : l'opération est destructive. Les données actuelles sont
     * d'abord écrites dans le cache, et le remplacement est transactionnel.
     */
    fun restaurer(sauvegarde: SauvegardeCephalees, onFini: (Boolean) -> Unit = {}) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val resultat = runCatching {
                withContext(Dispatchers.IO) {
                    val db = AppDb.get(app)
                    // Lu depuis la base, pas depuis les Flow : restaurer depuis
                    // Réglages ne collecte pas crises.value (initialement vide).
                    val crisesActuelles = dao.toutesMaintenant()
                    val addictionsActuelles = daoAddictions.toutesMaintenant()
                    val rechutesActuelles = daoAddictions.rechutesMaintenant()
                    // Filet de sécurité : l'état remplacé reste relisible un moment.
                    val secours = ExportManager.json(
                        app, crisesActuelles, addictionsActuelles, rechutesActuelles
                    )
                    Rappels.annulerTous(app, crisesActuelles.map { it.id })
                    db.withTransaction {
                        dao.toutSupprimer()
                        dao.insererTout(sauvegarde.crises.map { it.copy(id = 0) })

                        if (sauvegarde.addictions != null) {
                            daoAddictions.viderRechutes()
                            daoAddictions.toutSupprimer()
                            val correspondance = mutableMapOf<Long, Long>()
                            sauvegarde.addictions.forEachIndexed { index, a ->
                                // Deux addictions sans identifiant (fichier fabriqué à la
                                // main) ne doivent pas s'écraser dans la table.
                                val cle = if (a.id != 0L) a.id else -(index + 1).toLong()
                                correspondance[cle] = daoAddictions.ajouter(a.copy(id = 0))
                            }
                            val rechutes = sauvegarde.rechutes.orEmpty()
                                .filter { it.addictionId in correspondance }
                                .map { it.copy(id = 0, addictionId = correspondance.getValue(it.addictionId)) }
                            if (rechutes.isNotEmpty()) daoAddictions.ajouterToutesRechutes(rechutes)
                        }
                    }
                    secours
                }
            }
            resultat.onSuccess { secours ->
                // Une crise encore ouverte dans la sauvegarde doit retrouver son rappel.
                dao.toutesMaintenant().firstOrNull { it.finLe == null }?.let { ouverte ->
                    Rappels.programmer(app, ouverte.id)
                }
                val addictions = sauvegarde.addictions?.size
                message = buildString {
                    append("Sauvegarde restaurée · ${sauvegarde.crises.size} crises")
                    if (addictions != null) append(", $addictions addiction(s)")
                    append(" · état précédent : ${secours.nom}")
                }
                Diag.record("restauration", "${sauvegarde.crises.size} crises, ${addictions ?: "addictions inchangées"}")
                onFini(true)
            }.onFailure {
                message = "Restauration impossible : ${it.message}"
                Diag.record("restauration", it)
                onFini(false)
            }
        }
    }
}
