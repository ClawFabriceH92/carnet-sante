package com.fabrice.carnetsante

import com.fabrice.carnetsante.data.Repo
import com.fabrice.carnetsante.data.Resultat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RepoCalculTest {

    private fun r(code: String, nom: String, v: Double, u: String) =
        Resultat(id = 0, prelevementId = 7, code = code, nom = nom, valeur = v, unite = u)

    @Test
    fun homa_ir_a_partir_de_la_glycemie_et_de_l_insuline() {
        val calcules = Repo.calculer(
            listOf(r("GLY", "Glycémie", 0.92, "g/L"), r("INS", "Insuline", 6.2, "µUI/mL")),
            7
        )
        val homa = calcules.first { it.code == "HOMA" }
        // 0,92 g/L = 5,106 mmol/L ; 5,106 x 6,2 / 22,5 = 1,41
        assertEquals(1.41, homa.valeur, 0.01)
        assertEquals(7, homa.prelevementId)
    }

    @Test
    fun homa_absent_si_une_des_deux_valeurs_manque() {
        assertTrue(Repo.calculer(listOf(r("GLY", "Glycémie", 0.92, "g/L")), 7).isEmpty())
    }

    @Test
    fun cholesterol_non_hdl() {
        val calcules = Repo.calculer(
            listOf(r("CT", "Cholestérol total", 2.10, "g/L"), r("HDL", "HDL", 0.55, "g/L")),
            7
        )
        assertEquals(1.55, calcules.first { it.code == "NONHDL" }.valeur, 0.01)
    }
}
