package com.fabrice.carnetsante

import android.app.Application
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class CarnetApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // PDFBox-Android doit être initialisé avant toute lecture de PDF.
        PDFBoxResourceLoader.init(applicationContext)
    }
}
