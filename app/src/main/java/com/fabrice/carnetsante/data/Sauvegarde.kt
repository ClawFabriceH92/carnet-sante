package com.fabrice.carnetsante.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.zip.ZipInputStream

/**
 * Reconnaît le type d'une sauvegarde choisie par l'utilisateur, sans lui demander
 * de savoir laquelle vient de quel écran : JSON d'analyses, JSON des maux de tête,
 * ou archive ZIP contenant l'un ou l'autre (ou les deux, depuis la 1.4.4).
 */
object Sauvegarde {

    sealed interface Type {
        data object Analyses : Type
        data class Cephalees(val json: String) : Type

        /** Archive complète du carnet : analyses et/ou maux de tête dans le même fichier. */
        data class Complete(val analyses: Boolean, val cephalees: String?) : Type
        data object Inconnu : Type
    }

    suspend fun classer(context: Context, uri: Uri): Type = withContext(Dispatchers.IO) {
        val octets = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return@withContext Type.Inconnu
        classerOctets(octets)
    }

    /** Classification à partir du contenu seul (nom de fichier ignoré). */
    fun classerOctets(octets: ByteArray): Type {
        if (!estZip(octets)) return classerTexte(octets.decodeToString())

        // Archive : donnees.json = analyses ; un JSON contenant « crises » = maux de tête.
        var analyses = false
        var cephalees: String? = null
        runCatching {
            ZipInputStream(octets.inputStream()).use { zip ->
                var entree = zip.nextEntry
                while (entree != null) {
                    if (!entree.isDirectory && entree.name.endsWith(".json", ignoreCase = true)) {
                        val texte = zip.readBytes().decodeToString()
                        if (entree.name == "donnees.json" || texte.contains("\"prelevements\"")) analyses = true
                        if (texte.contains("\"crises\"")) cephalees = texte
                    }
                    zip.closeEntry()
                    entree = zip.nextEntry
                }
            }
        }
        return when {
            analyses && cephalees != null -> Type.Complete(analyses = true, cephalees = cephalees)
            cephalees != null -> Type.Cephalees(cephalees)
            analyses -> Type.Analyses
            else -> Type.Inconnu
        }
    }

    fun classerTexte(texte: String): Type = when {
        texte.contains("\"crises\"") -> Type.Cephalees(texte)
        texte.contains("\"prelevements\"") -> Type.Analyses
        else -> Type.Inconnu
    }

    private fun estZip(octets: ByteArray): Boolean =
        octets.size > 4 && octets[0] == 'P'.code.toByte() && octets[1] == 'K'.code.toByte()
}
