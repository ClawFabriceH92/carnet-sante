package com.fabrice.carnetsante

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fabrice.carnetsante.update.AutoUpdater
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Le bouton « Installer » ne faisait rien : le fichier était dans filesDir/updates
 * alors que file_paths.xml ne déclarait que cacheDir/updates, donc FileProvider
 * levait une exception silencieuse. Ce test fige la configuration correcte.
 */
@RunWith(AndroidJUnit4::class)
class InstallationInstrumentedTest {

    private fun apk(context: Context): File {
        val dir = File(context.filesDir, "updates").apply { mkdirs() }
        return File(dir, "carnet-sante-v9.9.9.apk").apply {
            writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x00))
        }
    }

    @Test
    fun fileprovider_resout_le_fichier_de_mise_a_jour() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val fichier = apk(ctx)
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", fichier)
        assertTrue("URI attendu en content://", uri.toString().startsWith("content://"))
        assertTrue(uri.toString().isNotBlank())
    }

    @Test
    fun l_intent_d_installation_est_receptionnable() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val fichier = apk(ctx)
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", fichier)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        assertTrue(
            "aucun installateur ne répond",
            ctx.packageManager.queryIntentActivities(intent, 0).isNotEmpty()
        )
    }

    @Test
    fun fichier_absent_ne_fait_pas_planter() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        // L'implémentation de Notes de frais avale l'erreur et la journalise.
        AutoUpdater.install(ctx, File(ctx.filesDir, "updates/inexistant.apk"))
    }
}
