package com.fabrice.carnetsante

import com.fabrice.carnetsante.data.Sauvegarde
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SauvegardeTest {

    private val cephalJson = """
        {"application":"suivi-maux-de-tete","format":1,"nombre":1,
         "crises":[{"debut_le":1762000000000,"niveau":5,"sommeil":"MOYEN"}]}
    """.trimIndent()

    private val analysesJson = """
        {"application":"Carnet Santé","version":1,
         "prelevements":[{"date":"2026-11-12","labo":"Biogroup","sha256":"abc","resultats":[]}]}
    """.trimIndent()

    @Test
    fun reconnait_une_sauvegarde_des_maux_de_tete() {
        val type = Sauvegarde.classerTexte(cephalJson)
        assertTrue(type is Sauvegarde.Type.Cephalees)
    }

    @Test
    fun reconnait_une_sauvegarde_des_analyses() {
        assertTrue(Sauvegarde.classerTexte(analysesJson) is Sauvegarde.Type.Analyses)
    }

    @Test
    fun refuse_un_fichier_etranger() {
        assertTrue(Sauvegarde.classerTexte("{\"autre\":1}") is Sauvegarde.Type.Inconnu)
        assertTrue(Sauvegarde.classerTexte("n'importe quoi") is Sauvegarde.Type.Inconnu)
    }

    @Test
    fun relit_les_addictions_et_les_rechutes_du_format_2() {
        val json = """
            {"application":"suivi-maux-de-tete","format":2,"nombre":0,
             "crises":[],
             "addictions":[{"id":4,"nom":"Alcool","ordre":0,"cree_le":1}],
             "rechutes":[{"addiction_id":4,"horodatage":2,"nombre":2,"note":"","cree_le":2}]}
        """.trimIndent()
        val s = com.fabrice.carnetsante.cephalees.export.ExportManager.lireJson(json)
        assertEquals(1, s.addictions!!.size)
        assertEquals("Alcool", s.addictions!![0].nom)
        assertEquals(1, s.rechutes!!.size)
        assertEquals(4, s.rechutes!![0].addictionId)
    }

    @Test
    fun normalise_la_casse_du_sommeil() {
        val s = com.fabrice.carnetsante.cephalees.export.ExportManager.lireJson(cephalJson)
        assertEquals("moyen", s.crises[0].sommeil)
    }

    @Test(expected = IllegalArgumentException::class)
    fun refuse_un_format_plus_recent() {
        val json = cephalJson.replace("\"format\":1", "\"format\":3")
        com.fabrice.carnetsante.cephalees.export.ExportManager.lireJson(json)
    }
}
