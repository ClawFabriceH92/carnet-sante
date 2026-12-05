package com.fabrice.carnetsante

import com.fabrice.carnetsante.data.VaccinActe
import com.fabrice.carnetsante.data.Vaccins
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDate

class VaccinsTest {

    private val aujourdHui = LocalDate.of(2026, 12, 5)
    private val dtcp = Vaccins.ref("DTCP")!!
    private val zona = Vaccins.ref("ZONA")!!
    private val ror = Vaccins.ref("ROR")!!

    private fun acte(code: String, date: String) = VaccinActe(code = code, nom = code, date = date)

    @Test
    fun sans_acte_le_statut_reste_non_renseigne() {
        val st = Vaccins.statut(dtcp, emptyList(), ageAnnees = 50, aujourdHui = aujourdHui)
        assertEquals(Vaccins.Etat.NON_RENSEIGNE, st.etat)
    }

    @Test
    fun rappel_dtcp_du_est_signale() {
        // Dernier rappel en 2010 : 10 ans plus tard, il est dépassé.
        val st = Vaccins.statut(dtcp, listOf(acte("DTCP", "2010-05-10")), 50, aujourdHui)
        assertEquals(Vaccins.Etat.RAPPEL_A_FAIRE, st.etat)
        assertEquals(LocalDate.of(2020, 5, 10), st.echeance)
    }

    @Test
    fun rappel_recent_reste_a_jour() {
        val st = Vaccins.statut(dtcp, listOf(acte("DTCP", "2023-03-01")), 50, aujourdHui)
        assertEquals(Vaccins.Etat.A_JOUR, st.etat)
        assertEquals(LocalDate.of(2033, 3, 1), st.echeance)
    }

    @Test
    fun une_seule_dose_sur_deux_est_un_schema_incomplet() {
        val st = Vaccins.statut(ror, listOf(acte("ROR", "2020-01-01")), 40, aujourdHui)
        assertEquals(Vaccins.Etat.A_COMMENCER, st.etat)
    }

    @Test
    fun deux_doses_de_ror_suffisent() {
        val st = Vaccins.statut(ror, listOf(acte("ROR", "2000-01-01"), acte("ROR", "2001-02-01")), 40, aujourdHui)
        assertEquals(Vaccins.Etat.A_JOUR, st.etat)
    }

    @Test
    fun zona_recommande_a_partir_de_65_ans() {
        val avant = Vaccins.statut(zona, emptyList(), ageAnnees = 60, aujourdHui = aujourdHui)
        val apres = Vaccins.statut(zona, emptyList(), ageAnnees = 67, aujourdHui = aujourdHui)
        assertEquals(Vaccins.Etat.NON_RENSEIGNE, avant.etat)
        assertEquals(Vaccins.Etat.RECOMMANDE_A_PARTIR_DE, apres.etat)
    }

    @Test
    fun le_catalogue_est_complet_et_sans_doublon() {
        assertEquals(Vaccins.catalogue.size, Vaccins.catalogue.map { it.code }.toSet().size)
        assertNotNull(Vaccins.ref("GRIPPE"))
        assertEquals(12, Vaccins.catalogue.size)
    }
}
