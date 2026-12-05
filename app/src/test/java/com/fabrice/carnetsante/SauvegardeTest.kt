package com.fabrice.carnetsante

import com.fabrice.carnetsante.data.Sauvegarde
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
}
