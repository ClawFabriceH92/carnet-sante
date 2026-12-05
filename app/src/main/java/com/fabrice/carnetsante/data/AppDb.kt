package com.fabrice.carnetsante.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Prelevement::class, Resultat::class, Jour::class, ActeDentaire::class, VaccinActe::class],
    version = 2,
    exportSchema = false
)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): Dao

    companion object {
        @Volatile private var instance: AppDb? = null

        /** Ajout de la table des vaccins, sans toucher aux données existantes. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `vaccins` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`code` TEXT NOT NULL, `nom` TEXT NOT NULL, `date` TEXT NOT NULL, " +
                        "`rappelPrevu` TEXT, `note` TEXT NOT NULL)"
                )
            }
        }

        fun get(context: Context): AppDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AppDb::class.java,
                "carnet-sante.db"
            ).addMigrations(MIGRATION_1_2).build().also { instance = it }
        }
    }
}
