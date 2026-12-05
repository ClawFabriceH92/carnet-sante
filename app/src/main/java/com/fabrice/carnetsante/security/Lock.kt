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
    private const val ITERATIONS = 120_000

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun pinDefini(c: Context): Boolean = prefs(c).getString(CLE_EMPREINTE, null) != null

    fun definirPin(c: Context, pin: String) {
        val sel = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val empreinte = deriver(pin, sel)
        prefs(c).edit()
            .putString(CLE_SEL, Base64.getEncoder().encodeToString(sel))
            .putString(CLE_EMPREINTE, empreinte)
            .apply()
    }

    fun verifier(c: Context, pin: String): Boolean {
        val p = prefs(c)
        val sel = p.getString(CLE_SEL, null) ?: return false
        val attendu = p.getString(CLE_EMPREINTE, null) ?: return false
        val selBytes = Base64.getDecoder().decode(sel)
        return MessageDigest.isEqual(
            deriver(pin, selBytes).toByteArray(),
            attendu.toByteArray()
        )
    }

    fun supprimerPin(c: Context) {
        prefs(c).edit().remove(CLE_SEL).remove(CLE_EMPREINTE).remove(CLE_BIOMETRIE).apply()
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

    fun pinValide(pin: String): Boolean = pin.length in 4..6 && pin.all { it.isDigit() }
}
