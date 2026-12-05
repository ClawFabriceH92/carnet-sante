package com.fabrice.carnetsante

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fabrice.carnetsante.data.AppDb
import com.fabrice.carnetsante.data.Jour
import com.fabrice.carnetsante.data.Prelevement
import com.fabrice.carnetsante.data.Repo
import com.fabrice.carnetsante.data.Resultat
import com.fabrice.carnetsante.pdf.PdfText
import com.fabrice.carnetsante.pdf.ResultatParser
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

/**
 * Test d'intégration sur appareil : fabrique un PDF de compte rendu, le fait
 * passer par la vraie extraction de texte (PDFBox) puis par le parseur, et
 * vérifie les valeurs lues.
 */
@RunWith(AndroidJUnit4::class)
class ImportInstrumentedTest {

    private val lignes = listOf(
        "LABORATOIRE BIOGROUP PARIS OUEST",
        "79 avenue de la Marne, 92600 Asnieres-sur-Seine",
        "Prelevement du 12/11/2026",
        "",
        "Hemoglobine (Hb)             14,2   g/dL     13,0 - 17,5",
        "Hematocrite                  42,1   %        40,0 - 52,0",
        "Volume globulaire moyen (VGM) 88    fL       80 - 100",
        "Leucocytes                   6,45   G/L      4,00 - 10,00",
        "Plaquettes                   245    G/L      150 - 400",
        "Glycemie a jeun              0,92   g/L      0,70 - 1,10",
        "HbA1c                        5,4    %        4,0 - 5,6",
        "Insuline a jeun              6,2    uUI/mL   2,6 - 24,9",
        "Cholesterol total            2,10   g/L      1,50 - 2,00",
        "HDL cholesterol              0,55   g/L      0,40 - 0,60",
        "LDL cholesterol              1,35   g/L      1,00 - 1,60",
        "Triglycerides                0,85   g/L      0,50 - 1,50",
        "ASAT (TGO)                   22     UI/L     5 - 35",
        "ALAT (TGP)                   28     UI/L     5 - 45",
        "Gamma GT                     31     UI/L     8 - 61",
        "Creatinine                   9,8    mg/L     7,0 - 13,0",
        "CRP                          1,2    mg/L     < 5,0",
        "Ferritine                    120    ug/L     30 - 400",
        "TSH                          1,85   mUI/L    0,27 - 4,20",
        "Vitamine D (25-OH)           32     ng/mL    30 - 60"
    )

    private fun fabriquerPdf(fichier: File) {
        PDDocument().use { doc ->
            val page = PDPage()
            doc.addPage(page)
            PDPageContentStream(doc, page).use { cs ->
                cs.beginText()
                cs.setFont(PDType1Font.HELVETICA, 10f)
                cs.setLeading(14f)
                cs.newLineAtOffset(40f, 760f)
                for (l in lignes) {
                    cs.showText(l); cs.newLine()
                }
                cs.endText()
            }
            doc.save(fichier)
        }
    }

    @Test
    fun pdf_reel_lu_et_parse_sur_l_appareil() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val pdf = File(ctx.cacheDir, "compte-rendu-test.pdf")
        fabriquerPdf(pdf)
        assertTrue("le PDF doit exister", pdf.length() > 500)

        val texte = PdfText.lire(ctx, Uri.fromFile(pdf))
        assertTrue("extraction PDFBox attendue, pas OCR", !texte.ocr)
        assertTrue("texte extrait trop court", texte.texte.length > 200)

        val extrait = ResultatParser.extraire(texte.texte)
        assertEquals("codes=" + extrait.resultats.map { it.code }, 20, extrait.resultats.size)
        val parCode = extrait.resultats.associateBy { it.code }
        assertEquals(14.2, parCode["HB"]!!.valeur, 0.001)
        assertEquals(0.92, parCode["GLY"]!!.valeur, 0.001)
        assertEquals(5.0, parCode["CRP"]!!.refMax!!, 0.001)
        assertEquals("2026-11-12", extrait.date)
    }

    @Test
    fun import_complet_dans_la_base() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, AppDb::class.java).allowMainThreadQueries().build()
        val pdf = File(ctx.cacheDir, "cr-import.pdf")
        fabriquerPdf(pdf)

        val r = Repo.importerPdf(ctx, db.dao(), Uri.fromFile(pdf))
        assertTrue(r.message, r.ok)
        assertEquals(20, r.nbResultats)
        // HOMA-IR et non-HDL sont calculés à l'import : 20 lues + 2 dérivées.
        assertEquals(22, db.dao().nbResultats())

        // Réimport du même fichier : refusé (empreinte identique).
        val encore = Repo.importerPdf(ctx, db.dao(), Uri.fromFile(pdf))
        assertTrue(!encore.ok && encore.message.contains("déjà importé"))
        db.close()
    }

    /**
     * Jeu de démonstration pour la revue d'ergonomie : deux prélèvements (pour les
     * tendances), deux semaines de données Garmin simulées et trois actes dentaires.
     * À supprimer avant livraison.
     */
    @Test
    fun remplir_la_base_de_demonstration() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val dao = AppDb.get(ctx).dao()
        if (dao.nbPrelevements() > 0) return@runBlocking

        val aujourdHui = LocalDate.now()
        val ancien = dao.insererPrelevement(
            Prelevement(date = aujourdHui.minusMonths(4).toString(), labo = "Biogroup", fichier = "", sha256 = "demo1")
        )
        dao.insererResultats(listOf(
            Resultat(prelevementId = ancien, code = "CT", nom = "Cholestérol total", valeur = 2.32, unite = "g/L", refMin = 1.5, refMax = 2.0),
            Resultat(prelevementId = ancien, code = "HDL", nom = "HDL cholestérol", valeur = 0.48, unite = "g/L", refMin = 0.4, refMax = 0.6),
            Resultat(prelevementId = ancien, code = "LDL", nom = "LDL cholestérol", valeur = 1.62, unite = "g/L", refMin = 1.0, refMax = 1.6),
            Resultat(prelevementId = ancien, code = "GLY", nom = "Glycémie à jeun", valeur = 0.98, unite = "g/L", refMin = 0.7, refMax = 1.1),
            Resultat(prelevementId = ancien, code = "INS", nom = "Insuline à jeun", valeur = 9.4, unite = "µUI/mL", refMin = 2.6, refMax = 24.9),
            Resultat(prelevementId = ancien, code = "FER", nom = "Fer sérique", valeur = 14.2, unite = "µmol/L", refMin = 11.0, refMax = 28.0)
        ))
        dao.insererResultats(Repo.calculer(dao.resultatsDe(ancien), ancien))

        val recent = dao.insererPrelevement(
            Prelevement(date = aujourdHui.minusDays(22).toString(), labo = "Biogroup", fichier = "", sha256 = "demo2")
        )
        dao.insererResultats(listOf(
            Resultat(prelevementId = recent, code = "CT", nom = "Cholestérol total", valeur = 2.10, unite = "g/L", refMin = 1.5, refMax = 2.0),
            Resultat(prelevementId = recent, code = "HDL", nom = "HDL cholestérol", valeur = 0.55, unite = "g/L", refMin = 0.4, refMax = 0.6),
            Resultat(prelevementId = recent, code = "LDL", nom = "LDL cholestérol", valeur = 1.35, unite = "g/L", refMin = 1.0, refMax = 1.6),
            Resultat(prelevementId = recent, code = "GLY", nom = "Glycémie à jeun", valeur = 0.92, unite = "g/L", refMin = 0.7, refMax = 1.1),
            Resultat(prelevementId = recent, code = "INS", nom = "Insuline à jeun", valeur = 6.2, unite = "µUI/mL", refMin = 2.6, refMax = 24.9),
            Resultat(prelevementId = recent, code = "FER", nom = "Fer sérique", valeur = 17.8, unite = "µmol/L", refMin = 11.0, refMax = 28.0),
            Resultat(prelevementId = recent, code = "TSH", nom = "TSH", valeur = 1.85, unite = "mUI/L", refMin = 0.27, refMax = 4.2),
            Resultat(prelevementId = recent, code = "VITD", nom = "Vitamine D (25-OH)", valeur = 24.0, unite = "ng/mL", refMin = 30.0, refMax = 60.0)
        ))
        dao.insererResultats(Repo.calculer(dao.resultatsDe(recent), recent))

        val jours = (0..29).map { i ->
            val d = aujourdHui.minusDays(i.toLong())
            Jour(
                date = d.toString(),
                pas = 5200 + (i * 137) % 4200,
                distanceM = 3800.0 + (i * 91) % 3000,
                calories = 2150.0 + (i * 13) % 400,
                fcRepos = 49 + (i % 6),
                sommeilMin = 385 + (i * 17) % 95,
                poidsKg = 78.4 - i * 0.03,
                masseGrasse = 18.2 - i * 0.02,
                etages = 6 + (i % 5)
            )
        }
        dao.upsertJours(jours)

        dao.insererActe(com.fabrice.carnetsante.data.ActeDentaire(dent = "16", type = "Couronne", date = aujourdHui.minusYears(2).toString(), note = "Couronne céramique"))
        dao.insererActe(com.fabrice.carnetsante.data.ActeDentaire(dent = "36", type = "Détartrage", date = aujourdHui.minusMonths(7).toString(), note = "Détartrage complet", prochainControle = aujourdHui.plusMonths(5).toString()))
        dao.insererActe(com.fabrice.carnetsante.data.ActeDentaire(dent = "26", type = "Carie", date = aujourdHui.minusMonths(3).toString(), note = "Composite occlusal"))
    }
}
