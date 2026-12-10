package com.fabrice.carnetsante

import com.fabrice.carnetsante.update.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun une_url_hors_du_depot_est_remplacee_par_l_url_officielle() {
        val body = """{"version":"9.9.9","apk":"https://exemple.invalid/app.apk","sha256":"abc123"}"""
        val resultat = UpdateChecker.parseManifest(body, "1.4.2")
        assertTrue(resultat is UpdateChecker.CheckResult.Available)
        val info = (resultat as UpdateChecker.CheckResult.Available).info
        assertEquals(UpdateChecker.APK_URL, info.apkUrl)
        assertEquals("abc123", info.sha256)
    }

    @Test
    fun une_url_du_depot_est_conservee() {
        val url = "https://github.com/${UpdateChecker.REPO}/releases/download/latest/app-release.apk"
        val body = """{"version":"9.9.9","apk":"$url"}"""
        val resultat = UpdateChecker.parseManifest(body, "1.4.2")
        val info = (resultat as UpdateChecker.CheckResult.Available).info
        assertEquals(url, info.apkUrl)
    }

    @Test
    fun une_version_identique_n_est_pas_une_mise_a_jour() {
        val body = """{"version":"1.4.2","apk":"https://github.com/${UpdateChecker.REPO}/x.apk"}"""
        assertTrue(UpdateChecker.parseManifest(body, "1.4.2") is UpdateChecker.CheckResult.UpToDate)
    }
}
