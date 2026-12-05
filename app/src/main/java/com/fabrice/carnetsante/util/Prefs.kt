package com.fabrice.carnetsante.util

import android.content.Context

/** Réglages simples, non sensibles. Le PIN a son propre fichier (security.Lock). */
object Prefs {

    private const val FICHIER = "carnet-prefs"
    private const val CLE_TAILLE = "tailleCm"
    private const val CLE_VERSION_IGNOREE = "versionIgnoree"
    private const val CLE_POIDS_OBJECTIF = "poidsObjectif"
    private const val CLE_GROUPE = "groupeSanguin"
    private const val CLE_NAISSANCE = "anneeNaissance"

    private fun p(c: Context) = c.getSharedPreferences(FICHIER, Context.MODE_PRIVATE)

    /** Taille en centimètres, 0 si inconnue. */
    fun taille(c: Context): Int = p(c).getInt(CLE_TAILLE, 0)

    fun definirTaille(c: Context, cm: Int) = p(c).edit().putInt(CLE_TAILLE, cm).apply()

    /** Objectif de poids en kg, null si non défini. */
    fun poidsObjectif(c: Context): Double? =
        p(c).getFloat(CLE_POIDS_OBJECTIF, 0f).takeIf { it > 0f }?.toDouble()

    fun definirPoidsObjectif(c: Context, kg: Double?) =
        p(c).edit().putFloat(CLE_POIDS_OBJECTIF, kg?.toFloat() ?: 0f).apply()

    /** Groupe sanguin ABO/Rh, chaîne vide si inconnu. */
    fun groupeSanguin(c: Context): String = p(c).getString(CLE_GROUPE, "").orEmpty()

    fun definirGroupeSanguin(c: Context, groupe: String) =
        p(c).edit().putString(CLE_GROUPE, groupe).apply()

    /** Année de naissance, 0 si inconnue. Sert aux recommandations par âge. */
    fun anneeNaissance(c: Context): Int = p(c).getInt(CLE_NAISSANCE, 0)

    fun definirAnneeNaissance(c: Context, annee: Int) =
        p(c).edit().putInt(CLE_NAISSANCE, annee).apply()

    fun ageAnnees(c: Context): Int? {
        val annee = anneeNaissance(c)
        if (annee < 1900) return null
        return java.time.LocalDate.now().year - annee
    }

    fun versionIgnoree(c: Context): String = p(c).getString(CLE_VERSION_IGNOREE, "").orEmpty()

    fun ignorerVersion(c: Context, v: String) = p(c).edit().putString(CLE_VERSION_IGNOREE, v).apply()
}
