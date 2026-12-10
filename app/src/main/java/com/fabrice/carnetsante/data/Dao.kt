package com.fabrice.carnetsante.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface Dao {

    @Query("SELECT * FROM prelevements ORDER BY date DESC")
    fun prelevements(): Flow<List<Prelevement>>

    @Query("SELECT * FROM prelevements ORDER BY date DESC")
    suspend fun prelevementsOnce(): List<Prelevement>

    @Query("SELECT * FROM prelevements WHERE id = :id")
    suspend fun prelevementParId(id: Long): Prelevement?

    @Query("SELECT * FROM resultats WHERE prelevementId = :id ORDER BY nom")
    suspend fun resultatsDe(id: Long): List<Resultat>

    @Query("SELECT * FROM resultats ORDER BY nom")
    fun tousResultats(): Flow<List<Resultat>>

    @Query("SELECT * FROM resultats WHERE code = :code")
    suspend fun resultatsParCode(code: String): List<Resultat>

    @Insert
    suspend fun insererPrelevement(p: Prelevement): Long

    @Insert
    suspend fun insererResultats(r: List<Resultat>)

    @Query("DELETE FROM resultats WHERE prelevementId = :id")
    suspend fun supprimerResultats(id: Long)

    @Query("DELETE FROM prelevements WHERE id = :id")
    suspend fun supprimerPrelevement(id: Long)

    @Query("SELECT * FROM quotidien ORDER BY date DESC")
    fun jours(): Flow<List<Jour>>

    @Query("SELECT * FROM quotidien WHERE date >= :depuis ORDER BY date")
    fun joursDepuis(depuis: String): Flow<List<Jour>>

    @Upsert
    suspend fun upsertJours(j: List<Jour>)

    @Query("SELECT * FROM quotidien ORDER BY date")
    suspend fun joursOnce(): List<Jour>

    @Query("SELECT * FROM quotidien WHERE date = :date")
    suspend fun jourParDate(date: String): Jour?

    @Query("SELECT * FROM vaccins ORDER BY date DESC")
    fun vaccins(): Flow<List<VaccinActe>>

    @Query("SELECT * FROM vaccins ORDER BY date")
    suspend fun vaccinsOnce(): List<VaccinActe>

    @Insert
    suspend fun insererVaccin(v: VaccinActe)

    @Query("DELETE FROM vaccins WHERE id = :id")
    suspend fun supprimerVaccin(id: Long)

    @Query("SELECT * FROM dents ORDER BY date")
    suspend fun actesOnce(): List<ActeDentaire>

    @Query("SELECT * FROM dents ORDER BY date DESC")
    fun actes(): Flow<List<ActeDentaire>>

    @Insert
    suspend fun insererActe(a: ActeDentaire)

    @Query("DELETE FROM dents WHERE id = :id")
    suspend fun supprimerActe(id: Long)

    @Query("SELECT COUNT(*) FROM prelevements")
    suspend fun nbPrelevements(): Int

    @Query("SELECT COUNT(*) FROM resultats")
    suspend fun nbResultats(): Int
}
