package com.fabrice.carnetsante

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fabrice.carnetsante.cephalees.export.ExportManager
import com.fabrice.carnetsante.data.Sauvegarde
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Le classement se fait sur le contenu, pas sur le nom : un URI content:// n'en donne aucun. */
@RunWith(AndroidJUnit4::class)
class SauvegardeInstrumentedTest {

    private val json = """
        {"application":"suivi-maux-de-tete","format":1,"nombre":1,
         "crises":[{"debut_le":1762000000000,"fin_le":1762007200000,"niveau":6,"sommeil":"MAUVAIS"}]}
    """.trimIndent()

    @Test
    fun classe_une_sauvegarde_cephalees_sans_regarder_le_nom() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val f = File(ctx.cacheDir, "document:1234")   // nom volontairement sans .json
        f.writeText(json)
        val type = Sauvegarde.classer(ctx, Uri.fromFile(f))
        assertTrue(type is Sauvegarde.Type.Cephalees)
        assertEquals(1, ExportManager.lireJson((type as Sauvegarde.Type.Cephalees).json).crises.size)
    }
}
