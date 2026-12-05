package com.fabrice.carnetsante.data

/**
 * Indice de masse corporelle : poids (kg) / taille (m)^2.
 * Repères OMS pour l'adulte. Ne tient pas compte de la masse musculaire :
 * un sportif musclé peut ressortir « en surpoids » sans excès de masse grasse.
 */
object Imc {

    data class Resultat(val valeur: Double, val categorie: String, val teinte: Int)

    const val TEINTE_NORMALE = 0
    const val TEINTE_ATTENTION = 1
    const val TEINTE_ALERTE = 2

    fun calculer(poidsKg: Double?, tailleCm: Int?): Double? {
        if (poidsKg == null || tailleCm == null || tailleCm < 100 || poidsKg <= 0) return null
        val m = tailleCm / 100.0
        return Math.round(poidsKg / (m * m) * 10.0) / 10.0
    }

    fun qualifier(valeur: Double): Resultat = when {
        valeur < 18.5 -> Resultat(valeur, "Insuffisance pondérale", TEINTE_ATTENTION)
        valeur < 25.0 -> Resultat(valeur, "Corpulence normale", TEINTE_NORMALE)
        valeur < 30.0 -> Resultat(valeur, "Surpoids", TEINTE_ATTENTION)
        else -> Resultat(valeur, "Obésité", TEINTE_ALERTE)
    }
}
