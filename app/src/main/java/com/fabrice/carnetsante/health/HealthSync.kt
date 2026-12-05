package com.fabrice.carnetsante.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.FloorsClimbedRecord
import androidx.health.connect.client.records.HeartRateRecord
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

        fun <T : Any> List<T>.ouVide(): List<T> = this

        val pas = runCatching {
            client.readRecords(ReadRecordsRequest(StepsRecord::class, filtre, pageSize = 1000)).records
        }.getOrDefault(emptyList())
        for (r in pas) {
            parJour.jour(r.startTime).pas = (parJour.jour(r.startTime).pas ?: 0) + r.count.toInt()
        }

        val distances = runCatching {
            client.readRecords(ReadRecordsRequest(DistanceRecord::class, filtre, pageSize = 1000)).records
        }.getOrDefault(emptyList())
        for (r in distances) {
            parJour.jour(r.startTime).distanceM = (parJour.jour(r.startTime).distanceM ?: 0.0) + r.distance.inMeters
        }

        val calories = runCatching {
            client.readRecords(ReadRecordsRequest(TotalCaloriesBurnedRecord::class, filtre, pageSize = 1000)).records
        }.getOrDefault(emptyList())
        for (r in calories) {
            parJour.jour(r.startTime).calories = (parJour.jour(r.startTime).calories ?: 0.0) + r.energy.inKilocalories
        }

        val etages = runCatching {
            client.readRecords(ReadRecordsRequest(FloorsClimbedRecord::class, filtre, pageSize = 1000)).records
        }.getOrDefault(emptyList())
        for (r in etages) {
            parJour.jour(r.startTime).etages = (parJour.jour(r.startTime).etages ?: 0) + r.floors.toInt()
        }

        val cardio = runCatching {
            client.readRecords(ReadRecordsRequest(HeartRateRecord::class, filtre, pageSize = 1000)).records
        }.getOrDefault(emptyList())
        for (r in cardio) {
            for (echantillon in r.samples) {
                val j = parJour.jour(echantillon.time)
                val bpm = echantillon.beatsPerMinute.toInt()
                j.fcRepos = if (j.fcRepos == null) bpm else minOf(j.fcRepos!!, bpm)
            }
        }

        val sommeils = runCatching {
            client.readRecords(ReadRecordsRequest(SleepSessionRecord::class, filtre, pageSize = 1000)).records
        }.getOrDefault(emptyList())
        for (r in sommeils) {
            val minutes = java.time.Duration.between(r.startTime, r.endTime).toMinutes().toInt()
            // Une nuit est rattachée au jour du réveil.
            val j = parJour.jour(r.endTime)
            j.sommeilMin = (j.sommeilMin ?: 0) + minutes
        }

        val poids = runCatching {
            client.readRecords(ReadRecordsRequest(WeightRecord::class, filtre, pageSize = 1000)).records
        }.getOrDefault(emptyList())
        for (r in poids) {
            parJour.jour(r.time).poidsKg = r.weight.inKilograms
        }

        val graisses = runCatching {
            client.readRecords(ReadRecordsRequest(BodyFatRecord::class, filtre, pageSize = 1000)).records
        }.getOrDefault(emptyList())
        for (r in graisses) {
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
            Resultat(jours, "${jours.size} jour(s) récupérés depuis Health Connect.")
        }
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
