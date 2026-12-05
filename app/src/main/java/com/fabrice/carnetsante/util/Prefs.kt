package com.fabrice.carnetsante.util

import android.content.Context

/** Réglages simples, non sensibles. Le PIN a son propre fichier (security.Lock). */
object Prefs {

    private const val FICHIER = "carnet-prefs"
    private const val CLE_TAILLE = "tailleCm"
    private const val CLE_VERSION_IGNOREE = "versionIgnoree"

    private fun p(c: Context) = c.getSharedPreferences(FICHIER, Context.MODE_PRIVATE)

    /** Taille en centimètres, 0 si inconnue. */
    fun taille(c: Context): Int = p(c).getInt(CLE_TAILLE, 0)

    fun definirTaille(c: Context, cm: Int) = p(c).edit().putInt(CLE_TAILLE, cm).apply()

    fun versionIgnoree(c: Context): String = p(c).getString(CLE_VERSION_IGNOREE, "").orEmpty()

    fun ignorerVersion(c: Context, v: String) = p(c).edit().putString(CLE_VERSION_IGNOREE, v).apply()
}
