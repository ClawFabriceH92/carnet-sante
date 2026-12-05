package com.fabrice.carnetsante.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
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
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.fabrice.carnetsante.data.Jour
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.SortedMap
import kotlin.reflect.KClass

/**
 * Lecture des données Garmin via Health Connect (sens unique Garmin -> Health Connect).
 * Tout est agrégé par jour et stocké localement ; aucune donnée ne sort du téléphone.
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

    fun disponible(context: Context): Boolean =
        HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    suspend fun accordees(context: Context): Set<String> = runCatching {
        HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions()
    }.getOrDefault(emptySet())

    data class Resultat(val jours: List<Jour>, val message: String)

    suspend fun synchroniser(context: Context, joursRetour: Long = 30): Resultat {
        if (!disponible(context)) {
            return Resultat(emptyList(), "Health Connect n'est pas installé sur ce téléphone.")
        }
        val client = HealthConnectClient.getOrCreate(context)
        val accordees = accordees(context)
        if (!accordees.containsAll(permissions)) {
            return Resultat(emptyList(), "Autorisations Health Connect incomplètes.")
        }

        val zone = ZoneId.systemDefault()
        val fin = LocalDate.now().plusDays(1).atStartOfDay(zone).toInstant()
        val debut = LocalDate.now().minusDays(joursRetour).atStartOfDay(zone).toInstant()
        val filtre = TimeRangeFilter.between(debut, fin)

        val parJour = sortedMapOf<String, MutableJour>()

        for (r in client.charger<StepsRecord> { j -> ReadRecordsRequest(StepsRecord::class, filtre, pageSize = 1000, pageToken = j) }) {
            parJour.jour(r.startTime).pas = (parJour.jour(r.startTime).pas ?: 0) + r.count.toInt()
        }
        for (r in client.charger<DistanceRecord> { j -> ReadRecordsRequest(DistanceRecord::class, filtre, pageSize = 1000, pageToken = j) }) {
            parJour.jour(r.startTime).distanceM = (parJour.jour(r.startTime).distanceM ?: 0.0) + r.distance.inMeters
        }
        for (r in client.charger<TotalCaloriesBurnedRecord> { j -> ReadRecordsRequest(TotalCaloriesBurnedRecord::class, filtre, pageSize = 1000, pageToken = j) }) {
            parJour.jour(r.startTime).calories = (parJour.jour(r.startTime).calories ?: 0.0) + r.energy.inKilocalories
        }
        for (r in client.charger<FloorsClimbedRecord> { j -> ReadRecordsRequest(FloorsClimbedRecord::class, filtre, pageSize = 1000, pageToken = j) }) {
            parJour.jour(r.startTime).etages = (parJour.jour(r.startTime).etages ?: 0) + r.floors.toInt()
        }

        // FC de repos : la valeur fournie par Garmin quand elle existe, sinon le
        // minimum des mesures de la journée.
        var reposFournie = false
        for (r in client.charger<RestingHeartRateRecord> { j -> ReadRecordsRequest(RestingHeartRateRecord::class, filtre, pageSize = 1000, pageToken = j) }) {
            reposFournie = true
            parJour.jour(r.time).fcRepos = r.beatsPerMinute.toInt()
        }
        for (r in client.charger<HeartRateRecord> { j -> ReadRecordsRequest(HeartRateRecord::class, filtre, pageSize = 1000, pageToken = j) }) {
            for (echantillon in r.samples) {
                val j = parJour.jour(echantillon.time)
                val bpm = echantillon.beatsPerMinute.toInt()
                if (!reposFournie) j.fcRepos = if (j.fcRepos == null) bpm else minOf(j.fcRepos!!, bpm)
            }
        }

        for (r in client.charger<SleepSessionRecord> { j -> ReadRecordsRequest(SleepSessionRecord::class, filtre, pageSize = 1000, pageToken = j) }) {
            val minutes = java.time.Duration.between(r.startTime, r.endTime).toMinutes().toInt()
            // Une nuit est rattachée au jour du réveil.
            val j = parJour.jour(r.endTime)
            j.sommeilMin = (j.sommeilMin ?: 0) + minutes
        }
        for (r in client.charger<WeightRecord> { j -> ReadRecordsRequest(WeightRecord::class, filtre, pageSize = 1000, pageToken = j) }) {
            parJour.jour(r.time).poidsKg = r.weight.inKilograms
        }
        for (r in client.charger<BodyFatRecord> { j -> ReadRecordsRequest(BodyFatRecord::class, filtre, pageSize = 1000, pageToken = j) }) {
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
        return if (jours.isEmpty()) {
            Resultat(emptyList(), "Aucune donnée Garmin sur la période. Vérifie que Garmin Connect synchronise bien vers Health Connect.")
        } else {
            val complets = jours.count { it.pas != null && it.sommeilMin != null }
            Resultat(jours, "${jours.size} jour(s) récupérés, dont $complets avec pas et sommeil.")
        }
    }

    /**
     * Lit TOUTES les pages : Garmin écrit les pas par tranches et une seule page
     * de 1 000 laissait les journées récentes vides.
     */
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
}
