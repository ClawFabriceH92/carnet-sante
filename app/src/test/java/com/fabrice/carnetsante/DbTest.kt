package com.fabrice.carnetsante

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fabrice.carnetsante.data.ActeDentaire
import com.fabrice.carnetsante.data.AppDb
import com.fabrice.carnetsante.data.Prelevement
import com.fabrice.carnetsante.data.Resultat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DbTest {

    private lateinit var db: AppDb

    @Before
    fun ouvrir() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDb::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun fermer() = db.close()

    @Test
    fun enregistre_un_prelevement_et_ses_resultats() = runBlocking {
        val id = db.dao().insererPrelevement(
            Prelevement(date = "2026-11-12", labo = "Biogroup", fichier = "f.pdf", sha256 = "abc")
        )
        db.dao().insererResultats(
            listOf(
                Resultat(prelevementId = id, code = "HB", nom = "Hémoglobine", valeur = 14.2, unite = "g/dL", refMin = 13.0, refMax = 17.5),
                Resultat(prelevementId = id, code = "CRP", nom = "CRP", valeur = 8.0, unite = "mg/L", refMax = 5.0)
            )
        )
        assertEquals(1, db.dao().nbPrelevements())
        assertEquals(2, db.dao().nbResultats())
        assertEquals(1, db.dao().resultatsDe(id).count { it.horsNorme })
    }

    @Test
    fun upsert_d_une_journee_ne_cree_pas_de_doublon() = runBlocking {
        db.dao().upsertJours(listOf(com.fabrice.carnetsante.data.Jour(date = "2026-11-12", pas = 5000)))
        db.dao().upsertJours(listOf(com.fabrice.carnetsante.data.Jour(date = "2026-11-12", pas = 8000)))
        val jours = db.dao().joursOnce()
        assertEquals(1, jours.size)
        assertEquals(8000, jours[0].pas)
    }

    @Test
    fun une_pesee_manuelle_ne_perd_pas_les_pas_du_jour() = runBlocking {
        db.dao().upsertJours(listOf(com.fabrice.carnetsante.data.Jour(date = "2026-12-04", pas = 8200, sommeilMin = 420)))
        val existant = db.dao().jourParDate("2026-12-04")!!
        db.dao().upsertJours(listOf(existant.copy(poidsKg = 78.4)))
        val apres = db.dao().jourParDate("2026-12-04")!!
        assertEquals(8200, apres.pas)
        assertEquals(420, apres.sommeilMin)
        assertEquals(78.4, apres.poidsKg!!, 0.001)
    }

    @Test
    fun acte_dentaire_est_supprimable() = runBlocking {
        db.dao().insererActe(ActeDentaire(dent = "16", type = "Couronne", date = "2026-10-01"))
        val acte = db.dao().actesOnce().first()
        db.dao().supprimerActe(acte.id)
        assertEquals(0, db.dao().actesOnce().size)
    }
}
