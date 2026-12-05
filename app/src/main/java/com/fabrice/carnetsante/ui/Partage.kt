package com.fabrice.carnetsante.ui

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/** Partage d'un fichier produit par l'app (archive, CSV) sans permission de stockage. */
fun partager(ctx: Context, fichier: File, mime: String, titre: String) {
    runCatching {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", fichier)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, titre)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(intent, titre).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
