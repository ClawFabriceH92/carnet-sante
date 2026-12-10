package com.fabrice.carnetsante.util

/**
 * Échappement CSV commun aux exports du carnet (analyses) et des maux de tête.
 * Sans guillemets, un laboratoire nommé « Labo A;B » décalait toutes les colonnes
 * du fichier remis au médecin.
 */
object Csv {
    fun echapper(champ: String): String =
        if (champ.any { it == ';' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + champ.replace("\"", "\"\"") + "\""
        } else {
            champ
        }

    fun ligne(champs: List<String>): String = champs.joinToString(";") { echapper(it) }
}
