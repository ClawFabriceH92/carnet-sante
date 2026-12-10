package com.fabrice.carnetsante

import com.fabrice.carnetsante.pdf.ResultatParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultatParserTest {

    private val compteRendu = """
        LABORATOIRE BIOGROUP PARIS OUEST
        79 avenue de la Marne, 92600 Asnières-sur-Seine
        Prélèvement du 12/11/2026 à 07h45

        Hémoglobine (Hb)            14,2   g/dL     13,0 - 17,5
        Hématocrite                 42,1   %        40,0 - 52,0
        Volume globulaire moyen (VGM) 88   fL       80 - 100
        Leucocytes                  6,45   G/L      4,00 - 10,00
        Plaquettes                  245    G/L      150 - 400
        Glycémie à jeun             0,92   g/L      0,70 - 1,10
        HbA1c                       5,4    %        4,0 - 5,6
        Insuline à jeun             6,2    µUI/mL   2,6 - 24,9
        Cholestérol total           2,10   g/L      1,50 - 2,00
        HDL cholestérol             0,55   g/L      0,40 - 0,60
        LDL cholestérol             1,35   g/L      1,00 - 1,60
        Triglycérides               0,85   g/L      0,50 - 1,50
        ASAT (TGO)                  22     UI/L     5 - 35
        ALAT (TGP)                  28     UI/L     5 - 45
        Gamma GT                    31     UI/L     8 - 61
        Créatinine                  9,8    mg/L     7,0 - 13,0
        CRP                         1,2    mg/L     < 5,0
        Ferritine                   120    µg/L     30 - 400
        TSH                         1,85   mUI/L    0,27 - 4,20
        Vitamine D (25-OH)          32     ng/mL    30 - 60
    """.trimIndent()

    @Test
    fun lit_un_compte_rendu_complet() {
        val r = ResultatParser.extraire(compteRendu)
        assertEquals(20, r.resultats.size)
        assertEquals("Biogroup", r.labo)
        assertEquals("2026-11-12", r.date)
    }

    @Test
    fun valeurs_unites_et_bornes() {
        val r = ResultatParser.extraire(compteRendu).resultats.associateBy { it.code }
        assertEquals(14.2, r["HB"]!!.valeur, 0.001)
        assertEquals("g/dL", r["HB"]!!.unite)
        assertEquals(13.0, r["HB"]!!.refMin!!, 0.001)
        assertEquals(17.5, r["HB"]!!.refMax!!, 0.001)

        assertEquals(88.0, r["VGM"]!!.valeur, 0.001)
        assertEquals("fL", r["VGM"]!!.unite)

        assertEquals(6.45, r["GB"]!!.valeur, 0.001)
        assertEquals("G/L", r["GB"]!!.unite)

        assertEquals(0.92, r["GLY"]!!.valeur, 0.001)
        assertEquals(5.4, r["HBA1C"]!!.valeur, 0.001)
        assertEquals(6.2, r["INS"]!!.valeur, 0.001)
        assertEquals("µUI/mL", r["INS"]!!.unite)
    }

    @Test
    fun les_parentheses_ne_sont_pas_des_valeurs() {
        val r = ResultatParser.extraire(compteRendu).resultats.associateBy { it.code }
        // « Vitamine D (25-OH) 32 » : 25 est dans le nom, pas une valeur.
        assertEquals(32.0, r["VITD"]!!.valeur, 0.001)
        assertEquals("ng/mL", r["VITD"]!!.unite)
        assertEquals(30.0, r["VITD"]!!.refMin!!, 0.001)
    }

    @Test
    fun borne_unilaterale_inferieure() {
        val r = ResultatParser.extraire(compteRendu).resultats.associateBy { it.code }
        assertEquals(1.2, r["CRP"]!!.valeur, 0.001)
        assertNull(r["CRP"]!!.refMin)
        assertEquals(5.0, r["CRP"]!!.refMax!!, 0.001)
    }

    @Test
    fun detection_hors_norme() {
        val r = ResultatParser.extraire(compteRendu).resultats
        val chol = r.first { it.code == "CT" }
        assertTrue(chol.valeur > chol.refMax!!)
    }

    @Test
    fun les_lignes_non_numeriques_sont_ignorees() {
        val texte = """
            Recherche de sang dans les urines : Négatif
            Anticorps anti-transglutaminase : Absence
            Commentaire du biologiste : bilan satisfaisant
        """.trimIndent()
        assertEquals(0, ResultatParser.extraire(texte).resultats.size)
    }

    @Test
    fun decimales_americaines_et_milliers() {
        assertEquals(14.2, ResultatParser.nombre("14.2")!!, 0.001)
        assertEquals(1234.5, ResultatParser.nombre("1 234,5")!!, 0.001)
        assertEquals(0.5, ResultatParser.nombre("<0,5")!!, 0.001)
        assertNull(ResultatParser.nombre("Négatif"))
    }

    @Test
    fun alias_court_ne_mange_pas_un_mot() {
        // « HT » ne doit pas se déclencher dans « CHUTE », et « fer » pas dans « ferritine ».
        val r = ResultatParser.extraire("CHUTE DE TENSION 12,0 mmHg 10 - 14\nFerritine 45 µg/L 30 - 400")
        assertEquals(1, r.resultats.size)
        assertEquals("FERRITINE", r.resultats[0].code)
    }

    @Test
    fun dates_francaises_et_americaines() {
        assertEquals("2026-11-12", ResultatParser.versIso("12/11/2026"))
        assertEquals("2026-11-12", ResultatParser.versIso("12.11.2026"))
        assertEquals("2026-11-12", ResultatParser.versIso("12-11-26"))
        assertNull(ResultatParser.versIso("32/13/2026"))
    }

    @Test
    fun la_date_de_naissance_ne_devient_pas_la_date_du_prelevement() {
        val texte = """
            LABORATOIRE BIOGROUP
            Patient : Jean DUPONT
            Né(e) le 04/02/1968
            Prélèvement du 12/11/2026 à 07h45
            Hémoglobine (Hb) 14,2 g/dL 13,0 - 17,5
        """.trimIndent()
        assertEquals("2026-11-12", ResultatParser.extraire(texte).date)
    }

    @Test
    fun sans_mot_cle_la_date_de_naissance_est_ecartee() {
        val texte = """
            Date de naissance : 04/02/1968
            Compte rendu du 12/11/2026
            Hémoglobine (Hb) 14,2 g/dL 13,0 - 17,5
        """.trimIndent()
        assertEquals("2026-11-12", ResultatParser.extraire(texte).date)
    }

    @Test
    fun affichage_francais() {
        assertEquals("14,2", ResultatParser.afficher(14.2))
        assertEquals("5", ResultatParser.afficher(5.0))
        assertEquals("5,35", ResultatParser.afficher(5.345))
    }
}
