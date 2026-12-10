package com.fabrice.carnetsante

import android.app.Application
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import java.io.File
import java.io.PrintWriter

class CarnetApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // PDFBox-Android doit être initialisé avant toute lecture de PDF.
        PDFBoxResourceLoader.init(applicationContext)

        // Dernier plantage conservé sur l'appareil : sans cela, la fenêtre de
        // Google Play est la seule trace disponible.
        val precedent = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { fil, erreur ->
            runCatching {
                val texte = java.io.StringWriter().also { flux ->
                    erreur.printStackTrace(PrintWriter(flux))
                }.toString()
                val dossier = File(filesDir, "export").apply { mkdirs() }
                File(dossier, "dernier-plantage.txt").writeText(
                    "Carnet Santé ${BuildConfig.VERSION_NAME}\n" +
                        "Android ${android.os.Build.VERSION.RELEASE} · ${android.os.Build.MODEL}\n\n" +
                        texte
                )
            }
            precedent?.uncaughtException(fil, erreur)
        }
    }
}
