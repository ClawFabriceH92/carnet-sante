package com.fabrice.carnetsante.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Texte d'un PDF : couche texte d'abord (PDFBox), OCR local seulement si le PDF
 * est un scan (aucun caractère extractible). Tout se passe sur l'appareil.
 */
object PdfText {

    data class Resultat(val texte: String, val ocr: Boolean, val pages: Int)

    suspend fun lire(context: Context, uri: Uri): Resultat = withContext(Dispatchers.IO) {
        PDFBoxResourceLoader.init(context.applicationContext)

        val textePdfBox = runCatching {
            context.contentResolver.openInputStream(uri)?.use { flux ->
                PDDocument.load(flux).use { doc ->
                    val pages = doc.numberOfPages
                    val texte = PDFTextStripper().apply { sortByPosition = true }.getText(doc)
                    Resultat(texte, ocr = false, pages = pages)
                }
            }
        }.getOrNull()

        if (textePdfBox != null && textePdfBox.texte.count { it.isLetter() } >= 120) {
            return@withContext textePdfBox
        }

        val ocr = runCatching { ocr(context, uri) }.getOrElse { "" }
        Resultat(ocr, ocr = true, pages = textePdfBox?.pages ?: 0)
    }

    private suspend fun ocr(context: Context, uri: Uri): String {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r")
            ?: return ""
        val texte = StringBuilder()
        ParcelFileDescriptor.AutoCloseInputStream(pfd).use { flux ->
            val tmp = java.io.File.createTempFile("scan", ".pdf", context.cacheDir)
            tmp.outputStream().use { out -> flux.copyTo(out) }
            val fd = ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY)
            fd.use { descripteur ->
                PdfRenderer(descripteur).use { rendu ->
                    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                    val max = minOf(rendu.pageCount, 10)
                    for (i in 0 until max) {
                        rendu.openPage(i).use { page ->
                            if (page.width <= 0 || page.height <= 0) return@use
                            val bmp = runCatching {
                                Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                            }.getOrNull() ?: return@use
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val image = InputImage.fromBitmap(bmp, 0)
                            runCatching { recognizer.process(image).await().text }
                                .getOrNull()?.let { texte.append(it).append('\n') }
                            bmp.recycle()
                        }
                    }
                    recognizer.close()
                }
            }
            tmp.delete()
        }
        return texte.toString()
    }
}
