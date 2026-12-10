package com.fabrice.carnetsante

import com.fabrice.carnetsante.cephalees.data.Crise
import com.fabrice.carnetsante.cephalees.util.Temps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Vérifie que le module « maux de tête » fusionné garde ses règles de calcul. */
class CephaleesTest {

    private val zone = ZoneId.systemDefault()
    private fun ms(jour: Int, heure: Int): Long =
        LocalDateTime.of(2026, 11, jour, heure, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun duree_en_heures_pleines() {
        assertEquals(2L, Temps.dureeHeures(ms(12, 9), ms(12, 11), ms(12, 12)))
    }

    @Test
    fun crise_en_cours_se_mesure_jusqu_a_maintenant() {
        assertEquals(3L, Temps.dureeHeures(ms(12, 9), null, ms(12, 12)))
    }

    @Test
    fun fin_avant_debut_est_reportee_au_lendemain() {
        val fin = LocalDateTime.of(2026, 11, 13, 2, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(fin, Temps.finReportee(ms(12, 22), heureFin = 2, heureDebut = 22, decalageJours = 1))
        assertTrue(Temps.franchitMinuit(ms(12, 22), fin))
    }

    @Test
    fun une_crise_de_six_heures_est_longue_mais_pas_forcement_tardive() {
        // Six heures en matinée : crise longue, mais elle ne « dépasse » pas la soirée.
        assertTrue(Temps.estLongue(ms(12, 8), ms(12, 14), ms(12, 20)))
        assertFalse(Temps.depasseSoiree(ms(12, 8), ms(12, 14), ms(12, 20)))
        // Finie à 23h : la soirée est dépassée.
        assertTrue(Temps.depasseSoiree(ms(12, 18), ms(12, 23), ms(12, 23)))
        assertFalse(Temps.estLongue(ms(12, 18), ms(12, 23), ms(12, 23)))
    }

    @Test
    fun crise_est_rattachee_a_son_jour_de_debut() {
        assertEquals(LocalDate.of(2026, 11, 12), Temps.jourLocal(ms(12, 23), zone))
        val c = Crise(debutLe = ms(12, 23), niveau = 5, sommeil = "BON")
        assertTrue(c.enCours)
        assertEquals(0, c.mgTotal)
    }

    @Test
    fun milligrammes_absorbes_et_listes_serialisees() {
        val c = Crise(
            debutLe = ms(12, 8), finLe = ms(12, 10), niveau = 4, sommeil = "MOYEN",
            symptomes = "nausée|lumère", efferalganPrises = 2, efferalganMg = 1000
        )
        assertEquals(2000, c.mgTotal)
        assertEquals(listOf("nausée", "lumère"), c.liste("symptomes"))
        assertTrue(c.aPrisQuelqueChose)
    }

    @Test
    fun une_crise_future_ne_rend_pas_les_stats_negatives() {
        val maintenant = ms(12, 12)
        val future = Crise(
            debutLe = ms(13, 9), niveau = 8,
            sommeil = com.fabrice.carnetsante.cephalees.data.Referentiels.SOMMEIL_MOYEN,
        )
        val bilan = com.fabrice.carnetsante.cephalees.data.Stats.bilan(listOf(future), maintenant, zone)
        assertEquals(30, bilan.joursSansDouleur)
        assertEquals(0.0, bilan.intensiteMoyenne, 0.001)
    }

    @Test
    fun les_declencheurs_ne_portent_que_sur_les_30_derniers_jours() {
        val maintenant = ms(12, 12)
        val ancienne = Crise(
            debutLe = ms(12, 8) - 90L * 24 * 3600 * 1000, niveau = 5,
            sommeil = com.fabrice.carnetsante.cephalees.data.Referentiels.SOMMEIL_MOYEN,
            declencheurs = "Stress",
        )
        val recente = Crise(
            debutLe = ms(12, 9), niveau = 5,
            sommeil = com.fabrice.carnetsante.cephalees.data.Referentiels.SOMMEIL_MOYEN,
            declencheurs = "Sommeil",
        )
        val bilan = com.fabrice.carnetsante.cephalees.data.Stats.bilan(
            listOf(ancienne, recente), maintenant, zone
        )
        assertEquals(listOf("Sommeil"), bilan.declencheurs.map { it.libelle })
    }
}
