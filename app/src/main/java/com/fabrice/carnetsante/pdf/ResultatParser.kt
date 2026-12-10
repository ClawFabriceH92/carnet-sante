package com.fabrice.carnetsante.pdf

import com.fabrice.carnetsante.data.Analytes
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Une ligne de résultat lue dans un compte rendu. */
data class LigneResultat(
    val code: String,
    val nom: String,
    val valeur: Double,
    val unite: String,
    val refMin: Double?,
    val refMax: Double?,
    val operateur: String? = null
)

/** Le contenu d'un compte rendu : entête + lignes reconnues. */
data class AnalyseExtraite(
    val labo: String,
    val date: String,
    val resultats: List<LigneResultat>,
    val lignesLues: Int
)

/**
 * Parseur déterministe de comptes rendus de biologie français.
 *
 * Aucun modèle de langage : on normalise la ligne (minuscules, sans accents), on
 * cherche un alias d'analyse connu avec bornes de mot, puis on lit le premier
 * nombre comme valeur et la plage « min - max » qui suit. Le parseur est
 * volontairement conservateur : une ligne dont la valeur n'est pas numérique
 * (Négatif, Absence, <0,5) est ignorée ou lue avec son opérateur.
 */
object ResultatParser {

    private val ESPACES = Regex("[\\s\\u00A0\\u202F]+")
    private val DATE = Regex("""\d{1,2}[/.-]\d{1,2}[/.-]\d{2,4}""")
    private val NOMBRE = Regex("""[<>]?\s*\d{1,3}(?:[ \u00A0]\d{3})+(?:[.,]\d+)?|[<>]?\s*\d+(?:[.,]\d+)?""")
    private val PLAGE = Regex("""(\d+(?:[.,]\d+)?)\s*(?:-|–|—|à)\s*(\d+(?:[.,]\d+)?)""")
    private val PARENTHESES = Regex("""\([^)]*\)""")
    private val INFERIEUR = Regex("""<\s*(\d+(?:[.,]\d+)?)""")
    private val SUPERIEUR = Regex("""(?<![<>])>\s*(\d+(?:[.,]\d+)?)""")

    /** Unités reconnues : clé normalisée -> écriture affichée. */
    private val UNITES: Map<String, String> = mapOf(
        "g/dl" to "g/dL", "g/l" to "g/L", "mg/l" to "mg/L", "mg/dl" to "mg/dL",
        "mmol/l" to "mmol/L", "umol/l" to "µmol/L", "ui/l" to "UI/L", "u/l" to "UI/L",
        "fl" to "fL", "pg" to "pg", "ng/ml" to "ng/mL", "pg/ml" to "pg/mL",
        "nmol/l" to "nmol/L", "pmol/l" to "pmol/L", "mui/l" to "mUI/L",
        "mui/ml" to "mUI/mL", "uui/ml" to "µUI/mL", "10^9/l" to "G/L", "10*9/l" to "G/L",
        "%" to "%", "mm" to "mm", "mm/h" to "mm", "index" to "index", "kui/l" to "kUI/L",
        "ug/l" to "µg/L", "ug/dl" to "µg/dL", "meq/l" to "mEq/L", "s" to "s",
        "ml/min/1,73m2" to "mL/min/1,73m²", "ui/ml" to "UI/mL"
    )
    private val UNITE = Regex(
        UNITES.keys.sortedByDescending { it.length }
            .joinToString("|") { Regex.escape(it) }
    )

    private val LABOS = listOf(
        "biogroup", "cerballiance", "eurofins", "inovie", "synlab", "biolab",
        "unilabs", "biomnis", "labazur", "labo", "laboratoire"
    )

    /** Minuscules, sans accents, espaces compactés. */
    fun normaliser(texte: String): String {
        val sansAccents = Normalizer.normalize(texte, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('µ', 'u').replace('μ', 'u')
        return sansAccents.lowercase().replace(ESPACES, " ").trim()
    }

    /** « 14,2 » -> 14.2 ; « 1 234,5 » -> 1234.5 ; « <0,5 » -> 0.5 (opérateur retenu à part). */
    fun nombre(brut: String): Double? {
        val nettoye = brut.replace("<", "").replace(">", "")
            .replace(" ", "").replace("\u00A0", "")
            .replace(',', '.')
        return nettoye.toDoubleOrNull()
    }

    fun operateur(brut: String): String? = when {
        brut.contains("<") -> "<"
        brut.contains(">") -> ">"
        else -> null
    }

    /** Lit une ligne ; renvoie null si ce n'est pas une ligne de résultat exploitable. */
    fun ligne(texte: String): LigneResultat? {
        val norm = normaliser(texte)
        if (norm.length < 4) return null
        val trouve = Analytes.chercher(norm) ?: return null
        val (analyte, finAlias) = trouve

        var reste = norm.substring(finAlias)
        reste = DATE.replace(reste, " ")
        // « (Hb) », « (25-OH) », « (TGO) » : le contenu entre parenthèses n'est pas une valeur.
        reste = PARENTHESES.replace(reste, " ")
        val nombres = NOMBRE.findAll(reste).toList()
        if (nombres.isEmpty()) return null

        val brutValeur = nombres[0].value
        val valeur = nombre(brutValeur) ?: return null

        val uniteLue = UNITE.find(reste)?.value?.let { UNITES[it] }

        var refMin: Double? = null
        var refMax: Double? = null
        val plage = PLAGE.find(reste)
        if (plage != null) {
            val a = nombre(plage.groupValues[1])
            val b = nombre(plage.groupValues[2])
            if (a != null && b != null && a < b) {
                refMin = a; refMax = b
            }
        } else if (nombres.size >= 3) {
            val a = nombre(nombres[1].value)
            val b = nombre(nombres[2].value)
            if (a != null && b != null && a < b) {
                refMin = a; refMax = b
            }
        }
        // Bornes unilatérales : « CRP 1,2 mg/L < 5,0 », « < 0,5 ».
        // On ne confond pas la valeur elle-même (« <0,5 ») avec une borne de référence.
        val finValeur = nombres[0].range.last
        if (refMin == null && refMax == null) {
            INFERIEUR.find(reste)?.takeIf { it.range.first > finValeur }
                ?.groupValues?.get(1)?.let { refMax = nombre(it) }
        }
        if (refMin == null && refMax == null) {
            SUPERIEUR.find(reste)?.takeIf { it.range.first > finValeur }
                ?.groupValues?.get(1)?.let { refMin = nombre(it) }
        }

        // Une valeur qui n'est ni la borne basse ni la borne haute d'une plage lue
        // deux fois (cas des lignes « nom valeur min max ») est acceptée telle quelle.
        // « G/L » et « g/L » se ressemblent une fois la ligne passée en minuscules :
        // pour une numération, l'unité canonique de l'analyse tranche.
        val unite = when {
            uniteLue == null -> analyte.unite
            uniteLue.equals(analyte.unite, ignoreCase = true) -> analyte.unite
            else -> uniteLue
        }

        return LigneResultat(
            code = analyte.code,
            nom = analyte.nom,
            valeur = valeur,
            unite = unite,
            refMin = refMin,
            refMax = refMax,
            operateur = operateur(brutValeur)
        )
    }

    private val MOTS_PRELEVEMENT = listOf(
        "prelevement", "preleve", "recueil", "examen du", "date du", "realise le"
    )

    /**
     * Date du prélèvement, pas la première date du document. Un compte rendu
     * commence souvent par la date de naissance du patient : la chercher dans une
     * fenêtre autour d'un mot-clé de prélèvement, puis écarter les dates de
     * naissance, évite de dater toutes les analyses de 1968.
     */
    fun date(texte: String): String {
        val norm = normaliser(texte)
        val candidats = DATE.findAll(norm)
            .mapNotNull { c -> versIso(c.value)?.let { it to c.range } }
            .toList()

        fun estDateDeNaissance(plage: IntRange): Boolean {
            val avant = norm.substring(maxOf(0, plage.first - 32), plage.first)
            return avant.contains("naissance") || avant.contains("ne(e) le") ||
                avant.contains("ne le") || avant.contains("nee le")
        }

        candidats.firstOrNull { (_, plage) ->
            if (estDateDeNaissance(plage)) return@firstOrNull false
            val fenetre = norm.substring(
                maxOf(0, plage.first - 48),
                minOf(norm.length, plage.last + 48),
            )
            MOTS_PRELEVEMENT.any { fenetre.contains(it) }
        }?.let { return it.first }

        candidats.firstOrNull { (_, plage) -> !estDateDeNaissance(plage) }
            ?.let { return it.first }

        return LocalDate.now().toString()
    }

    /** Accepte jj/mm/aaaa, jj/mm/aa, jj-mm-aaaa, jj.mm.aaaa. */
    fun versIso(brut: String): String? {
        val parts = brut.split(Regex("[/.-]"))
        if (parts.size != 3) return null
        val j = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        var a = parts[2].toIntOrNull() ?: return null
        if (a < 100) a += 2000
        if (m !in 1..12 || j !in 1..31 || a !in 1900..2100) return null
        return runCatching { LocalDate.of(a, m, j).toString() }.getOrNull()
    }

    fun labo(texte: String): String {
        val norm = normaliser(texte)
        val trouve = LABOS.firstOrNull { norm.contains(it) }
        return when (trouve) {
            null -> "Laboratoire"
            "labo", "laboratoire" -> "Laboratoire"
            else -> trouve.replaceFirstChar { it.uppercase() }
        }
    }

    /**
     * Extrait tout le compte rendu. Les doublons de code sont écartés (première
     * occurrence gardée) : certains PDF réimpriment le même paramètre en synthèse.
     */
    fun extraire(texte: String): AnalyseExtraite {
        val lignes = texte.split(Regex("\r?\n"))
        val vus = mutableSetOf<String>()
        val resultats = mutableListOf<LigneResultat>()
        for (l in lignes) {
            val r = ligne(l) ?: continue
            if (vus.add(r.code)) resultats.add(r)
        }
        return AnalyseExtraite(
            labo = labo(texte.take(2000)),
            date = date(texte),
            resultats = resultats,
            lignesLues = lignes.size
        )
    }

    /** Format d'affichage français : 14,2 avec 2 décimales au plus. */
    fun afficher(v: Double): String {
        val arrondi = Math.round(v * 100.0) / 100.0
        return if (arrondi == Math.floor(arrondi)) arrondi.toLong().toString()
        else String.format("%.2f", arrondi).replace('.', ',').trimEnd('0').trimEnd(',')
    }

    fun afficherDate(iso: String): String = runCatching {
        LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    }.getOrDefault(iso)
}
