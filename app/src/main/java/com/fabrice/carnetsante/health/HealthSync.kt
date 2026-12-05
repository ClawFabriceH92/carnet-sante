package com.fabrice.carnetsante.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.FloorsClimbedRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.fabrice.carnetsante.data.Jour
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import java.util.SortedMap
import kotlin.reflect.KClass

/**
 * Lecture des données Garmin via Health Connect (sens unique Garmin -> Health Connect).
 *
 * Les totaux quotidiens passent par l'API d'agrégation de Health Connect (regroupée
 * par jour) : c'est elle qui recompose correctement des séries quand le fournisseur
 * écrit des enregistrements cumulatifs ou par tranches. La lecture brute, elle, ne
 * servait qu'à additionner des morceaux et laissait des journées vides.
 */
object HealthSync {

    val permissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(RestingHeartRateRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getReadPermission(BodyFatRecord::class),
        HealthPermission.getReadPermission(FloorsClimbedRecord::class)
    )

    /** Permissions sans lesquelles la synchronisation n'a aucun intérêt. */
    val essentielles: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class)
    )

    /**
     * Suffisant pour synchroniser : certaines versions de Health Connect ne
     * connaissent pas encore toutes les permissions demandées (FC de repos par
     * exemple). Exiger la totalité laissait le bouton Synchroniser désactivé.
     */
    fun suffisant(accordees: Set<String>): Boolean = accordees.any { it in essentielles }

    fun disponible(context: Context): Boolean =
        HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    suspend fun accordees(context: Context): Set<String> = runCatching {
        HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions()
    }.getOrDefault(emptySet())

    data class Resultat(val jours: List<Jour>, val message: String)

    /** Nombre d'enregistrements réellement présents dans Health Connect, par type. */
    data class Inventaire(val lignes: List<Pair<String, Int>>) {
        fun nombre(type: String): Int = lignes.firstOrNull { it.first == type }?.second ?: 0
    }

    suspend fun inventaire(context: Context, joursRetour: Long = 30): Inventaire {
        if (!disponible(context)) return Inventaire(emptyList())
        val client = HealthConnectClient.getOrCreate(context)
        val zone = ZoneId.systemDefault()
        val filtre = TimeRangeFilter.between(
            LocalDate.now().minusDays(joursRetour).atStartOfDay(zone).toInstant(),
            LocalDate.now().plusDays(1).atStartOfDay(zone).toInstant()
        )
        val lignes = listOf(
            "Pas" to client.compter(StepsRecord::class, filtre),
            "Sommeil" to client.compter(SleepSessionRecord::class, filtre),
            "Fréquence cardiaque" to client.compter(HeartRateRecord::class, filtre),
            "FC de repos" to client.compter(RestingHeartRateRecord::class, filtre),
            "Distance" to client.compter(DistanceRecord::class, filtre),
            "Calories" to client.compter(TotalCaloriesBurnedRecord::class, filtre),
            "Étages" to client.compter(FloorsClimbedRecord::class, filtre),
            "Poids" to client.compter(WeightRecord::class, filtre),
            "Masse grasse" to client.compter(BodyFatRecord::class, filtre)
        )
        return Inventaire(lignes)
    }

    suspend fun synchroniser(context: Context, joursRetour: Long = 30): Resultat {
        if (!disponible(context)) {
            return Resultat(emptyList(), "Health Connect n'est pas installé sur ce téléphone.")
        }
        val client = HealthConnectClient.getOrCreate(context)
        val accordees = accordees(context)
        if (!suffisant(accordees)) {
            return Resultat(emptyList(), "Aucune autorisation Health Connect accordée : appuie sur Autoriser.")
        }

        val zone = ZoneId.systemDefault()
        val fin = LocalDate.now().plusDays(1).atStartOfDay(zone).toInstant()
        val debut = LocalDate.now().minusDays(joursRetour).atStartOfDay(zone).toInstant()
        val filtre = TimeRangeFilter.between(debut, fin)
        val parJour = sortedMapOf<String, MutableJour>()

        // Totaux quotidiens calculés par Health Connect lui-même.
        client.agreger(StepsRecord.COUNT_TOTAL, filtre).forEach { (jour, v) ->
            parJour.jour(jour).pas = v.toInt()
        }
        client.agreger(DistanceRecord.DISTANCE_TOTAL, filtre).forEach { (jour, v) ->
            parJour.jour(jour).distanceM = v
        }
        client.agreger(TotalCaloriesBurnedRecord.ENERGY_TOTAL, filtre).forEach { (jour, v) ->
            parJour.jour(jour).calories = v
        }
        client.agreger(FloorsClimbedRecord.FLOORS_CLIMBED_TOTAL, filtre).forEach { (jour, v) ->
            parJour.jour(jour).etages = v.toInt()
        }
        // Sommeil : la durée agrégée est en millisecondes.
        client.agreger(SleepSessionRecord.SLEEP_DURATION_TOTAL, filtre).forEach { (jour, v) ->
            parJour.jour(jour).sommeilMin = (v / 60_000.0).toInt()
        }

        // FC de repos fournie par Garmin, sinon minimum des mesures du jour.
        var reposFournie = false
        for (r in runCatching { client.charger<RestingHeartRateRecord> { j ->
            ReadRecordsRequest(RestingHeartRateRecord::class, filtre, pageSize = 1000, pageToken = j)
        } }.getOrDefault(emptyList())) {
            reposFournie = true
            parJour.jour(r.time).fcRepos = r.beatsPerMinute.toInt()
        }
        if (!reposFournie) {
            for (r in client.charger<HeartRateRecord> { j ->
                ReadRecordsRequest(HeartRateRecord::class, filtre, pageSize = 1000, pageToken = j)
            }) {
                for (echantillon in r.samples) {
                    val j = parJour.jour(echantillon.time)
                    val bpm = echantillon.beatsPerMinute.toInt()
                    j.fcRepos = if (j.fcRepos == null) bpm else minOf(j.fcRepos!!, bpm)
                }
            }
        }
        for (r in runCatching { client.charger<WeightRecord> { j ->
            ReadRecordsRequest(WeightRecord::class, filtre, pageSize = 1000, pageToken = j)
        } }.getOrDefault(emptyList())) {
            parJour.jour(r.time).poidsKg = r.weight.inKilograms
        }
        for (r in runCatching { client.charger<BodyFatRecord> { j ->
            ReadRecordsRequest(BodyFatRecord::class, filtre, pageSize = 1000, pageToken = j)
        } }.getOrDefault(emptyList())) {
            parJour.jour(r.time).masseGrasse = r.percentage.value
        }

        val jours = parJour.map { (date, j) ->
            Jour(
                date = date,
                pas = j.pas,
                distanceM = j.distanceM,
                calories = j.calories,
                fcRepos = j.fcRepos,
                sommeilMin = j.sommeilMin,
                poidsKg = j.poidsKg,
                masseGrasse = j.masseGrasse,
                etages = j.etages
            )
        }
        if (jours.isEmpty()) {
            return Resultat(
                emptyList(),
                "Aucune donnée sur la période. Vérifie dans Garmin Connect : Paramètres > Santé Connect, et que la montre a synchronisé."
            )
        }
        val sansPas = jours.count { it.pas == null }
        val sansSommeil = jours.count { it.sommeilMin == null }
        val note = buildString {
            append("${jours.size} jour(s) récupérés")
            if (sansPas == jours.size) append(" · aucun pas fourni par Garmin")
            if (sansSommeil == jours.size) append(" · aucun sommeil fourni par Garmin")
        }
        return Resultat(jours, note)
    }

    /** Agrégation par jour ; renvoie la date locale et la valeur. */
    private suspend fun HealthConnectClient.agreger(
        metrique: AggregateMetric<*>,
        filtre: TimeRangeFilter
    ): Map<String, Double> {
        val reponse = runCatching {
            aggregateGroupByPeriod(
                AggregateGroupByPeriodRequest(
                    metrics = setOf(metrique),
                    timeRangeFilter = filtre,
                    timeRangeSlicer = Period.ofDays(1)
                )
            )
        }.getOrNull() ?: return emptyMap()
        val sortie = mutableMapOf<String, Double>()
        for (groupe in reponse) {
            val valeur = groupe.result[metrique] ?: continue
            val jour = groupe.startTime.atZone(ZoneId.systemDefault()).toLocalDate().toString()
            sortie[jour] = when (valeur) {
                is Long -> valeur.toDouble()
                is Double -> valeur
                is java.time.Duration -> valeur.toMillis().toDouble()
                else -> (valeur as? Number)?.toDouble() ?: continue
            }
        }
        return sortie
    }

    private suspend fun <T : Record> HealthConnectClient.compter(
        type: KClass<T>,
        filtre: TimeRangeFilter
    ): Int = charger<T> { jeton ->
        ReadRecordsRequest(type, filtre, pageSize = 1000, pageToken = jeton)
    }.size

    private suspend fun <T : Record> HealthConnectClient.charger(
        requete: (String?) -> ReadRecordsRequest<T>
    ): List<T> {
        val sortie = mutableListOf<T>()
        var jeton: String? = null
        var pages = 0
        do {
            val reponse = readRecords(requete(jeton))
            sortie += reponse.records
            jeton = reponse.pageToken
            pages++
        } while (jeton != null && pages < 80)
        return sortie
    }

    private fun Instant.localDate(): String =
        atZone(ZoneId.systemDefault()).toLocalDate().toString()

    private class MutableJour {
        var pas: Int? = null
        var distanceM: Double? = null
        var calories: Double? = null
        var fcRepos: Int? = null
        var sommeilMin: Int? = null
        var poidsKg: Double? = null
        var masseGrasse: Double? = null
        var etages: Int? = null
    }

    private fun SortedMap<String, MutableJour>.jour(instant: Instant): MutableJour =
        getOrPut(instant.localDate()) { MutableJour() }

    private fun SortedMap<String, MutableJour>.jour(date: String): MutableJour =
        getOrPut(date) { MutableJour() }
}
