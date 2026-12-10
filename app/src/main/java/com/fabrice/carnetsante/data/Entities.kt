package com.fabrice.carnetsante.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Un prélèvement sanguin (un PDF importé, une date). */
@Entity(tableName = "prelevements")
data class Prelevement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val labo: String,
    val fichier: String,
    val sha256: String,
    val importeLe: Long = System.currentTimeMillis()
)

/** Un résultat d'analyse rattaché à un prélèvement. */
@Entity(
    tableName = "resultats",
    indices = [Index("prelevementId"), Index("code")]
)
data class Resultat(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val prelevementId: Long,
    val code: String,
    val nom: String,
    val valeur: Double,
    val unite: String,
    val refMin: Double? = null,
    val refMax: Double? = null,
    /** « < » ou « > » quand le laboratoire imprime une borne (« CRP < 0,5 »). */
    val operateur: String? = null
) {
    val horsNorme: Boolean
        get() {
            // Une valeur bornée n'est pas comparable à la borne du même côté :
            // « < 0,5 » ne prouve pas que le résultat est sous le minimum.
            if (refMin != null && operateur != "<" && valeur < refMin) return true
            if (refMax != null && operateur != ">" && valeur > refMax) return true
            return false
        }
}

/** Une journée de données Garmin, via Health Connect. */
@Entity(tableName = "quotidien")
data class Jour(
    @PrimaryKey val date: String,
    val pas: Int? = null,
    val distanceM: Double? = null,
    val calories: Double? = null,
    val fcRepos: Int? = null,
    val sommeilMin: Int? = null,
    val poidsKg: Double? = null,
    val masseGrasse: Double? = null,
    val etages: Int? = null,
    val synchroLe: Long = System.currentTimeMillis()
)

/** Un acte dentaire, sur une dent au numérotation FDI. */
@Entity(tableName = "dents")
data class ActeDentaire(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dent: String,
    val type: String,
    val date: String,
    val note: String = "",
    val prochainControle: String? = null
)

/** Résultat enrichi pour l'affichage des tendances. */
data class PointMesure(
    val date: String,
    val valeur: Double,
    val refMin: Double?,
    val refMax: Double?,
    val operateur: String? = null
)
