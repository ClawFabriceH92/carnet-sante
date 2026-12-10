package com.fabrice.carnetsante.security

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Verrouillage de l'app : code PIN à 4 à 6 chiffres, dérivé en PBKDF2-HMAC-SHA256
 * avec un sel aléatoire. Le PIN n'est jamais stocké en clair, jamais envoyé.
 */
object Lock {

    private const val PREFS = "carnet-securite"
    private const val CLE_SEL = "sel"
    private const val CLE_EMPREINTE = "empreinte"
    private const val CLE_BIOMETRIE = "biometrie"
    private const val CLE_ECHECS = "echecs"
    private const val CLE_BLOQUE_JUSQUA = "bloque_jusqua"
    private const val CLE_LONGUEUR = "longueur"
    private const val ITERATIONS = 120_000

    /** Après ce nombre d'échecs, chaque nouvel essai attend un délai doublé. */
    private const val ECHECS_AVANT_DELAI = 5
    private const val DELAI_BASE_MS = 30_000L
    private const val DELAI_MAX_MS = 15 * 60_000L

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun pinDefini(c: Context): Boolean = prefs(c).getString(CLE_EMPREINTE, null) != null

    /** Longueur du PIN défini, 0 pour un PIN créé avant l'enregistrement de celle-ci. */
    fun longueurPin(c: Context): Int = prefs(c).getInt(CLE_LONGUEUR, 0)

    fun definirPin(c: Context, pin: String) {
        val sel = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val empreinte = deriver(pin, sel)
        prefs(c).edit()
            .putString(CLE_SEL, Base64.getEncoder().encodeToString(sel))
            .putString(CLE_EMPREINTE, empreinte)
            .putInt(CLE_LONGUEUR, pin.length)
            .remove(CLE_ECHECS)
            .remove(CLE_BLOQUE_JUSQUA)
            .apply()
    }

    /** Secondes avant de pouvoir réessayer ; 0 si aucun blocage n'est en cours. */
    fun secondesRestantes(c: Context): Long {
        val restant = prefs(c).getLong(CLE_BLOQUE_JUSQUA, 0L) - System.currentTimeMillis()
        return if (restant <= 0) 0 else (restant + 999) / 1000
    }

    fun verifier(c: Context, pin: String, compterEchec: Boolean = true): Boolean {
        if (secondesRestantes(c) > 0) return false
        val p = prefs(c)
        val sel = p.getString(CLE_SEL, null) ?: return false
        val attendu = p.getString(CLE_EMPREINTE, null) ?: return false
        val selBytes = Base64.getDecoder().decode(sel)
        val ok = MessageDigest.isEqual(
            deriver(pin, selBytes).toByteArray(),
            attendu.toByteArray()
        )
        if (!compterEchec) return ok
        val edition = p.edit()
        if (ok) {
            edition.remove(CLE_ECHECS).remove(CLE_BLOQUE_JUSQUA)
        } else {
            val echecs = p.getInt(CLE_ECHECS, 0) + 1
            edition.putInt(CLE_ECHECS, echecs)
            if (echecs >= ECHECS_AVANT_DELAI) {
                val exposant = (echecs - ECHECS_AVANT_DELAI).coerceAtMost(5)
                val delai = (DELAI_BASE_MS shl exposant).coerceAtMost(DELAI_MAX_MS)
                edition.putLong(CLE_BLOQUE_JUSQUA, System.currentTimeMillis() + delai)
            }
        }
        edition.apply()
        return ok
    }

    fun supprimerPin(c: Context) {
        prefs(c).edit()
            .remove(CLE_SEL).remove(CLE_EMPREINTE).remove(CLE_BIOMETRIE)
            .remove(CLE_ECHECS).remove(CLE_BLOQUE_JUSQUA).remove(CLE_LONGUEUR)
            .apply()
    }

    fun biometrieActive(c: Context): Boolean = prefs(c).getBoolean(CLE_BIOMETRIE, false)

    fun reglerBiometrie(c: Context, actif: Boolean) {
        prefs(c).edit().putBoolean(CLE_BIOMETRIE, actif).apply()
    }

    /** PBKDF2-HMAC-SHA256, 120 000 itérations : ~0,1 s sur un téléphone récent. */
    fun deriver(pin: String, sel: ByteArray): String {
        val spec = PBEKeySpec(pin.toCharArray(), sel, ITERATIONS, 256)
        val cles = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return Base64.getEncoder().encodeToString(cles)
    }

    /** Un nouveau code fait 6 chiffres : 4 chiffres ne résistent pas à un script. */
    fun pinValide(pin: String): Boolean = pin.length == 6 && pin.all { it.isDigit() }
}
