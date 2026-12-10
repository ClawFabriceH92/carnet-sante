package com.fabrice.carnetsante.cephalees.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Une addiction suivie par l'utilisateur : antalgiques, jeux, écrans, sucre…
 *
 * Le nom est libre, l'ordre sert à ranger la liste. Rien n'est imposé : l'app
 * ne juge pas, elle compte. Une addiction supprimée emporte ses rechutes.
 */
@Entity(tableName = "addiction")
data class Addiction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nom: String,
    val ordre: Int = 0,
    val creeLe: Long = System.currentTimeMillis(),
)

/**
 * Une rechute : « ça s'est reproduit [nombre] fois à cet instant ».
 *
 * Le nombre est séparé de l'horodatage pour deux raisons : on peut déclarer
 * trois épisodes d'un coup, et les statistiques additionnent les quantités
 * plutôt que les lignes saisies.
 */
@Entity(tableName = "rechute")
data class Rechute(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val addictionId: Long,
    val horodatage: Long,
    val nombre: Int = 1,
    val note: String = "",
    val creeLe: Long = System.currentTimeMillis(),
)

@Dao
interface AddictionDao {

    @Query("SELECT * FROM addiction ORDER BY ordre, nom")
    fun toutes(): Flow<List<Addiction>>

    @Query("SELECT * FROM rechute ORDER BY horodatage DESC")
    fun rechutes(): Flow<List<Rechute>>

    @Query("SELECT * FROM addiction ORDER BY ordre, nom")
    suspend fun toutesMaintenant(): List<Addiction>

    @Query("SELECT * FROM rechute ORDER BY horodatage DESC")
    suspend fun rechutesMaintenant(): List<Rechute>

    @Insert
    suspend fun ajouter(addiction: Addiction): Long

    @Query("DELETE FROM addiction WHERE id = :id")
    suspend fun supprimer(id: Long)

    @Query("DELETE FROM addiction")
    suspend fun toutSupprimer()

    @Query("DELETE FROM rechute WHERE addictionId = :id")
    suspend fun supprimerRechutesDe(id: Long)

    @Insert
    suspend fun ajouterRechute(rechute: Rechute): Long

    @Query("DELETE FROM rechute WHERE id = :id")
    suspend fun supprimerRechute(id: Long)

    @Query("DELETE FROM rechute")
    suspend fun viderRechutes()

    @Insert
    suspend fun ajouterTout(addictions: List<Addiction>): List<Long>

    @Insert
    suspend fun ajouterToutesRechutes(rechutes: List<Rechute>)
}
