package com.fabrice.carnetsante.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.fabrice.carnetsante.data.ActeDentaire
import com.fabrice.carnetsante.data.AppDb
import com.fabrice.carnetsante.data.Dao
import com.fabrice.carnetsante.data.Jour
import com.fabrice.carnetsante.data.Repo
import com.fabrice.carnetsante.data.Tendance
import com.fabrice.carnetsante.data.Tendances
import com.fabrice.carnetsante.health.HealthSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class AppViewModel(app: Application) : AndroidViewModel(app) {

    val dao: Dao = AppDb.get(app).dao()

    val prelevements = dao.prelevements().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val jours = dao.jours().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val vaccins = dao.vaccins().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val actes = dao.actes().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    var message by mutableStateOf<String?>(null)
    var occupe by mutableStateOf(false)
        private set
    var tendances by mutableStateOf<List<Tendance>>(emptyList())
        private set
    var hcAccordees by mutableStateOf(false)
        private set
    var hcDisponible by mutableStateOf(false)
        private set

    private val _jourSelectionne = MutableStateFlow<String?>(null)
    val jourSelectionne: StateFlow<String?> = _jourSelectionne

    fun rafraichirTendances() {
        viewModelScope.launch { tendances = Tendances.calculer(dao) }
    }

    fun verifierHealthConnect() {
        val ctx = getApplication<Application>()
        hcDisponible = HealthSync.disponible(ctx)
        viewModelScope.launch {
            hcAccordees = hcDisponible && HealthSync.suffisant(HealthSync.accordees(ctx))
        }
    }

    fun importerPdf(uri: Uri) {
        occupe = true
        viewModelScope.launch {
            val r = runCatching { Repo.importerPdf(getApplication(), dao, uri) }
                .getOrElse { Repo.ResultatImport(false, "Import impossible : ${it.javaClass.simpleName}") }
            message = r.message
            occupe = false
            rafraichirTendances()
        }
    }

    fun importerArchive(uri: Uri) {
        occupe = true
        viewModelScope.launch {
            val r = runCatching { Repo.importerArchive(getApplication(), dao, uri) }
                .getOrElse { Repo.ResultatImport(false, "Import impossible : ${it.javaClass.simpleName}") }
            message = r.message
            occupe = false
            rafraichirTendances()
        }
    }

    fun synchroniserGarmin() {
        occupe = true
        viewModelScope.launch {
            val r = runCatching { HealthSync.synchroniser(getApplication()) }
                .getOrElse { HealthSync.Resultat(emptyList(), "Synchronisation impossible : ${it.javaClass.simpleName}") }
            if (r.jours.isNotEmpty()) dao.upsertJours(r.jours)
            message = r.message
            occupe = false
            verifierHealthConnect()
        }
    }

    fun exporterArchive(onFichier: (File) -> Unit) {
        occupe = true
        viewModelScope.launch {
            try {
                val f = Repo.exporterArchive(getApplication(), dao)
                onFichier(f)
            } catch (e: Exception) {
                // Sans ce filet, une erreur d'écriture laissait occupe = true et
                // bloquait tous les exports jusqu'au redémarrage.
                message = "Export impossible : ${e.message ?: e.javaClass.simpleName}"
            } finally {
                occupe = false
            }
        }
    }

    fun exporterCsv(onFichier: (File) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val texte = Repo.exporterCsv(dao)
                    val dossier = File(getApplication<Application>().cacheDir, "exports").apply { mkdirs() }
                    val f = File(dossier, "analyses-${java.time.LocalDate.now()}.csv")
                    f.writeText(texte)
                    f
                }
            }.onSuccess(onFichier)
                .onFailure { message = "Export CSV impossible : ${it.message ?: it.javaClass.simpleName}" }
        }
    }

    /** Pesée manuelle : on complète la journée existante sans écraser pas, sommeil, etc. */
    fun enregistrerPoids(date: String, kg: Double) {
        viewModelScope.launch {
            val existant = dao.jourParDate(date)
            dao.upsertJours(listOf((existant ?: Jour(date = date)).copy(poidsKg = kg, synchroLe = System.currentTimeMillis())))
            message = "Pesée enregistrée : ${String.format("%.1f", kg).replace('.', ',')} kg"
        }
    }

    fun ajouterVaccin(code: String, nom: String, date: String, rappel: String?, note: String) {
        viewModelScope.launch {
            dao.insererVaccin(
                com.fabrice.carnetsante.data.VaccinActe(
                    code = code, nom = nom, date = date, rappelPrevu = rappel, note = note
                )
            )
            message = "Vaccin enregistré : $nom"
        }
    }

    fun supprimerVaccin(id: Long) {
        viewModelScope.launch { dao.supprimerVaccin(id) }
    }

    fun ajouterActe(dent: String, type: String, date: String, note: String, prochain: String?) {
        viewModelScope.launch {
            dao.insererActe(ActeDentaire(dent = dent, type = type, date = date, note = note, prochainControle = prochain))
        }
    }

    fun supprimerActe(id: Long) {
        viewModelScope.launch { dao.supprimerActe(id) }
    }

    fun supprimerPrelevement(id: Long) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val prelevement = dao.prelevementParId(id)
            runCatching {
                // Les deux DELETE doivent réussir ensemble : sinon un prélèvement
                // sans résultats resterait et son sha256 bloquerait le réimport.
                AppDb.get(app).withTransaction {
                    dao.supprimerResultats(id)
                    dao.supprimerPrelevement(id)
                }
            }.onSuccess {
                // Le compte rendu complet ne doit pas rester sur le disque après
                // la suppression, ni repartir dans la prochaine archive exportée.
                prelevement?.fichier?.takeIf { it.isNotBlank() }?.let { nom ->
                    val fichier = File(File(app.filesDir, "pdfs"), File(nom).name)
                    if (fichier.exists() && !fichier.delete()) {
                        message = "Prélèvement supprimé, mais le PDF n'a pas pu être effacé."
                    }
                }
                rafraichirTendances()
            }.onFailure {
                message = "Suppression impossible : ${it.javaClass.simpleName}"
            }
        }
    }

    fun oublierMessage() { message = null }

    init {
        rafraichirTendances()
        verifierHealthConnect()
    }
}
