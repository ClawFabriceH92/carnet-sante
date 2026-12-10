package com.fabrice.carnetsante

import com.fabrice.carnetsante.data.Repo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** L'import d'archive ne doit jamais écrire hors de filesDir/pdfs (Zip Slip). */
class RepoArchiveTest {

    @get:Rule
    val dossier = TemporaryFolder()

    @Test
    fun accepte_un_nom_de_fichier_simple() {
        val pdfs = dossier.newFolder("pdfs")
        val f = Repo.cheminPdf(pdfs, "pdfs/abc123.pdf")
        assertNotNull(f)
        assertEquals(pdfs.canonicalFile, f!!.parentFile)
    }

    @Test
    fun refuse_une_traversee_de_repertoire() {
        val pdfs = dossier.newFolder("pdfs")
        assertNull(Repo.cheminPdf(pdfs, "pdfs/../../shared_prefs/carnet-securite.xml"))
    }

    @Test
    fun refuse_un_sous_dossier_et_un_chemin_absolu() {
        val pdfs = dossier.newFolder("pdfs")
        assertNull(Repo.cheminPdf(pdfs, "pdfs/sous/dossier.pdf"))
        assertNull(Repo.cheminPdf(pdfs, "pdfs//etc/passwd"))
        assertNull(Repo.cheminPdf(pdfs, "pdfs/.."))
    }
}
