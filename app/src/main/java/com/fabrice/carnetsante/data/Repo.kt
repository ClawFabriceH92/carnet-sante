package com.fabrice.carnetsante.data

import android.content.Context
import android.net.Uri
import com.fabrice.carnetsante.cephalees.data.AppDb
import com.fabrice.carnetsante.cephalees.export.ExportManager
import com.fabrice.carnetsante.pdf.PdfText
import com.fabrice.carnetsante.pdf.ResultatParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Import d'un PDF de biologie, export de la base (JSON + PDF) et export CSV
 * pour le médecin. Toutes les opérations restent sur l'appareil.
 */
object Repo {

    data class ResultatImport(
        val ok: Boolean,
        val message: String,
        val prelevementId: Long? = null,
        val nbResultats: Int = 0
    )

    /** Plafonds de sécurité pour une archive reçue : ni zip bomb, ni milliers d'entrées. */
    private const val ENTREES_MAX = 500
    private const val TAILLE_JSON_MAX = 5L * 1024 * 1024
    private const val TAILLE_PDF_MAX = 25L * 1024 * 1024

    /**
     * Destination d'une entrée « pdfs/… ». Le nom doit être un simple nom de
     * fichier et le chemin canonique doit rester un enfant direct de [dossier] :
     * une entrée « pdfs/../../shared_prefs/carnet-securite.xml » est refusée.
     */
    internal fun cheminPdf(dossier: File, nomEntree: String): File? {
        val base = nomEntree.removePrefix("pdfs/")
        if (base.isBlank() || base == "." || base == ".." ||
            base.contains('/') || base.contains('\\')
        ) return null
        val racine = dossier.canonicalFile
        val fichier = File(racine, base).canonicalFile
        return if (fichier.parentFile == racine) fichier else null
    }

    /** Lit une entrée avec un plafond : [ZipInputStream] ne connaît pas la taille décompressée. */
    private fun lireEntree(zip: ZipInputStream, max: Long): ByteArray {
        val sortie = ByteArrayOutputStream()
        val tampon = ByteArray(8192)
        var total = 0L
        while (true) {
            val lus = zip.read(tampon)
            if (lus < 0) break
            total += lus
            if (total > max) throw IOException("Entrée d'archive trop volumineuse")
            sortie.write(tampon, 0, lus)
        }
        return sortie.toByteArray()
    }

    private fun sha256(octets: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(octets).joinToString("") { "%02x".format(it) }

    suspend fun importerPdf(context: Context, dao: Dao, uri: Uri): ResultatImport =
        withContext(Dispatchers.IO) {
            val octets = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext ResultatImport(false, "Fichier illisible.")
            val empreinte = sha256(octets)

            val existant = dao.prelevementsOnce().firstOrNull { it.sha256 == empreinte }
            if (existant != null) {
                return@withContext ResultatImport(
                    false, "Ce compte rendu est déjà importé (${ResultatParser.afficherDate(existant.date)})."
                )
            }

            val texte = PdfText.lire(context, uri)
            if (texte.texte.isBlank()) {
                return@withContext ResultatImport(false, "Aucun texte lisible dans ce PDF.")
            }
            val extrait = ResultatParser.extraire(texte.texte)
            if (extrait.resultats.size < 3) {
                return@withContext ResultatImport(
                    false,
                    "Seulement ${extrait.resultats.size} analyse(s) reconnue(s). Le format du laboratoire n'est peut-être pas encore géré."
                )
            }

            val dossier = File(context.filesDir, "pdfs").apply { mkdirs() }
            val fichier = File(dossier, "$empreinte.pdf")
            if (!fichier.exists()) fichier.writeBytes(octets)

            val id = dao.insererPrelevement(
                Prelevement(
                    date = extrait.date,
                    labo = extrait.labo,
                    fichier = fichier.name,
                    sha256 = empreinte
                )
            )
            val resultats = extrait.resultats.map {
                Resultat(
                    prelevementId = id,
                    code = it.code,
                    nom = it.nom,
                    valeur = it.valeur,
                    unite = it.unite,
                    refMin = it.refMin,
                    refMax = it.refMax,
                    operateur = it.operateur
                )
            }
            dao.insererResultats(resultats + calculer(resultats, id))

            ResultatImport(
                true,
                "${resultats.size} analyse(s) importée(s) depuis ${extrait.labo}, prélèvement du ${ResultatParser.afficherDate(extrait.date)}" +
                    if (texte.ocr) " (lecture OCR)" else "",
                id,
                resultats.size
            )
        }

    /** Analyses dérivées : HOMA-IR et cholestérol non-HDL, jamais lues dans un PDF. */
    fun calculer(resultats: List<Resultat>, prelevementId: Long): List<Resultat> {
        val parCode = resultats.associateBy { it.code }
        val sortie = mutableListOf<Resultat>()

        val gly = parCode["GLY"]
        val ins = parCode["INS"]
        if (gly != null && ins != null) {
            // HOMA-IR = glycémie (mmol/L) x insuline (µUI/mL) / 22,5. Le laboratoire
            // peut imprimer la glycémie en g/L, mmol/L ou mg/dL : on convertit selon
            // l'unité lue, et on ne calcule rien si elle est inconnue.
            val mmol = when (gly.unite.trim().lowercase()) {
                "g/l" -> gly.valeur * 5.55
                "g/dl" -> gly.valeur * 10 * 5.55
                "mmol/l" -> gly.valeur
                "mg/dl" -> gly.valeur / 18.0
                else -> null
            }
            if (mmol != null) {
                val homa = Math.round(mmol * ins.valeur / 22.5 * 100.0) / 100.0
                // Pas de borne « laboratoire » : 2,4 est un repère de littérature,
                // pas une norme imprimée sur le compte rendu.
                sortie += Resultat(
                    prelevementId = prelevementId, code = "HOMA", nom = "HOMA-IR",
                    valeur = homa, unite = "index", refMin = null, refMax = null
                )
            }
        }
        val ct = parCode["CT"]
        val hdl = parCode["HDL"]
        if (ct != null && hdl != null) {
            val nonHdl = Math.round((ct.valeur - hdl.valeur) * 100.0) / 100.0
            sortie += Resultat(
                prelevementId = prelevementId, code = "NONHDL", nom = "Cholestérol non-HDL",
                valeur = nonHdl, unite = "g/L", refMin = null, refMax = null
            )
        }
        return sortie
    }

    /** CSV lisible par Excel et par le médecin : séparateur ; et BOM UTF-8. */
    suspend fun exporterCsv(dao: Dao): String {
        val prelevements = dao.prelevementsOnce()
        val sb = StringBuilder("\uFEFF")
        sb.append("date;laboratoire;analyse;code;valeur;operateur;unite;min;max;hors_norme\n")
        for (p in prelevements) {
            for (r in dao.resultatsDe(p.id)) {
                sb.append(
                    com.fabrice.carnetsante.util.Csv.ligne(
                        listOf(
                            p.date, p.labo, r.nom, r.code,
                            ResultatParser.afficher(r.valeur), r.operateur.orEmpty(), r.unite,
                            r.refMin?.let { ResultatParser.afficher(it) }.orEmpty(),
                            r.refMax?.let { ResultatParser.afficher(it) }.orEmpty(),
                            if (r.horsNorme) "oui" else "non"
                        )
                    )
                )
                sb.append('\n')
            }
        }
        return sb.toString()
    }

    /** Archive complète : donnees.json + pdfs/ + analyses.csv. */
    suspend fun exporterArchive(context: Context, dao: Dao): File =
        withContext(Dispatchers.IO) {
            // Dans cacheDir/exports, seul dossier du cache déclaré au FileProvider.
            val dossier = File(context.cacheDir, "exports").apply { mkdirs() }
            dossier.listFiles { f -> f.name.startsWith("carnet-sante-") && f.extension == "zip" }
                ?.sortedByDescending { it.lastModified() }
                ?.drop(1)
                ?.forEach { it.delete() }
            val fichier = File(dossier, "carnet-sante-${LocalDate.now()}.zip")
            ZipOutputStream(fichier.outputStream().buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("donnees.json"))
                zip.write(versJson(dao).toByteArray())
                zip.closeEntry()

                zip.putNextEntry(ZipEntry("analyses.csv"))
                zip.write(exporterCsv(dao).toByteArray())
                zip.closeEntry()

                val dossier = File(context.filesDir, "pdfs")
                dossier.listFiles()?.forEach { pdf ->
                    zip.putNextEntry(ZipEntry("pdfs/${pdf.name}"))
                    pdf.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }

                // Les maux de tête vivent dans leur propre base : sans cette entrée, la
                // restauration d'une archive du carnet les oublierait.
                if (context.getDatabasePath("maux-de-tete.db").exists()) {
                    val cephalees = AppDb.get(context)
                    zip.putNextEntry(ZipEntry("maux-de-tete.json"))
                    zip.write(
                        ExportManager.texteJson(
                            cephalees.dao().toutesMaintenant(),
                            cephalees.addictions().toutesMaintenant(),
                            cephalees.addictions().rechutesMaintenant(),
                        ).toByteArray(),
                    )
                    zip.closeEntry()
                }
            }
            fichier
        }

    suspend fun versJson(dao: Dao): String {
        val racine = JSONObject()
        racine.put("application", "Carnet Santé")
        racine.put("version", 1)
        val prelevements = JSONArray()
        for (p in dao.prelevementsOnce()) {
            val o = JSONObject()
                .put("date", p.date)
                .put("labo", p.labo)
                .put("fichier", p.fichier)
                .put("sha256", p.sha256)
            val rs = JSONArray()
            for (r in dao.resultatsDe(p.id)) {
                rs.put(
                    JSONObject()
                        .put("code", r.code).put("nom", r.nom)
                        .put("valeur", r.valeur).put("unite", r.unite)
                        .put("operateur", r.operateur ?: JSONObject.NULL)
                        .put("min", r.refMin ?: JSONObject.NULL)
                        .put("max", r.refMax ?: JSONObject.NULL)
                )
            }
            o.put("resultats", rs)
            prelevements.put(o)
        }
        racine.put("prelevements", prelevements)

        val jours = JSONArray()
        for (j in dao.joursOnce()) {
            jours.put(
                JSONObject().put("date", j.date).put("pas", j.pas ?: JSONObject.NULL)
                    .put("distanceM", j.distanceM ?: JSONObject.NULL)
                    .put("calories", j.calories ?: JSONObject.NULL)
                    .put("fcRepos", j.fcRepos ?: JSONObject.NULL)
                    .put("sommeilMin", j.sommeilMin ?: JSONObject.NULL)
                    .put("poidsKg", j.poidsKg ?: JSONObject.NULL)
                    .put("masseGrasse", j.masseGrasse ?: JSONObject.NULL)
                    .put("etages", j.etages ?: JSONObject.NULL)
            )
        }
        racine.put("jours", jours)

        val actes = JSONArray()
        for (a in dao.actesOnce()) {
            actes.put(
                JSONObject().put("dent", a.dent).put("type", a.type).put("date", a.date)
                    .put("note", a.note).put("prochainControle", a.prochainControle ?: JSONObject.NULL)
            )
        }
        racine.put("dents", actes)

        val vaccins = JSONArray()
        for (v in dao.vaccinsOnce()) {
            vaccins.put(
                JSONObject().put("code", v.code).put("nom", v.nom).put("date", v.date)
                    .put("rappelPrevu", v.rappelPrevu ?: JSONObject.NULL).put("note", v.note)
            )
        }
        racine.put("vaccins", vaccins)
        return racine.toString(2)
    }

    /** Import d'une archive ZIP exportée par l'app (ou du seul donnees.json). */
    suspend fun importerArchive(context: Context, dao: Dao, uri: Uri): ResultatImport =
        withContext(Dispatchers.IO) {
            val nom = uri.lastPathSegment.orEmpty()
            val json: String
            if (nom.endsWith(".json", ignoreCase = true)) {
                json = context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
                    ?: return@withContext ResultatImport(false, "Fichier illisible.")
            } else {
                var trouve: String? = null
                val dossier = File(context.filesDir, "pdfs").apply { mkdirs() }
                context.contentResolver.openInputStream(uri)?.use { flux ->
                    ZipInputStream(flux.buffered()).use { zip ->
                        var entree = zip.nextEntry
                        var entrees = 0
                        while (entree != null) {
                            entrees++
                            if (entrees > ENTREES_MAX) {
                                return@withContext ResultatImport(false, "Archive refusée : trop de fichiers.")
                            }
                            when {
                                entree.name == "donnees.json" ->
                                    trouve = lireEntree(zip, TAILLE_JSON_MAX).decodeToString()
                                entree.name.startsWith("pdfs/") && !entree.isDirectory -> {
                                    val f = cheminPdf(dossier, entree.name)
                                        ?: return@withContext ResultatImport(
                                            false, "Archive refusée : nom de fichier PDF invalide."
                                        )
                                    if (!f.exists()) f.writeBytes(lireEntree(zip, TAILLE_PDF_MAX))
                                }
                            }
                            zip.closeEntry()
                            entree = zip.nextEntry
                        }
                    }
                }
                json = trouve ?: return@withContext ResultatImport(false, "Archive sans donnees.json.")
            }

            val racine = runCatching { JSONObject(json) }.getOrNull()
                ?: return@withContext ResultatImport(false, "JSON illisible.")
            val existants = dao.prelevementsOnce().map { it.sha256 }.toMutableSet()
            val prelevements = racine.optJSONArray("prelevements") ?: JSONArray()
            var importes = 0
            var analyses = 0
            for (i in 0 until prelevements.length()) {
                val p = prelevements.getJSONObject(i)
                val empreinte = p.optString("sha256")
                if (empreinte in existants) continue
                val id = dao.insererPrelevement(
                    Prelevement(
                        date = p.optString("date"),
                        labo = p.optString("labo"),
                        fichier = p.optString("fichier"),
                        sha256 = p.optString("sha256")
                    )
                )
                val rs = p.optJSONArray("resultats") ?: JSONArray()
                val liste = mutableListOf<Resultat>()
                for (j in 0 until rs.length()) {
                    val r = rs.getJSONObject(j)
                    liste += Resultat(
                        prelevementId = id,
                        code = r.optString("code"),
                        nom = r.optString("nom"),
                        valeur = r.optDouble("valeur", 0.0),
                        unite = r.optString("unite"),
                        refMin = if (r.isNull("min")) null else r.optDouble("min"),
                        refMax = if (r.isNull("max")) null else r.optDouble("max"),
                        operateur = if (r.isNull("operateur")) null else r.optString("operateur").ifBlank { null }
                    )
                }
                dao.insererResultats(liste)
                existants += empreinte
                importes++; analyses += liste.size
            }
            val jours = racine.optJSONArray("jours") ?: JSONArray()
            val aJour = mutableListOf<Jour>()
            for (i in 0 until jours.length()) {
                val j = jours.getJSONObject(i)
                aJour += Jour(
                    date = j.optString("date"),
                    pas = if (j.isNull("pas")) null else j.optInt("pas"),
                    distanceM = if (j.isNull("distanceM")) null else j.optDouble("distanceM"),
                    calories = if (j.isNull("calories")) null else j.optDouble("calories"),
                    fcRepos = if (j.isNull("fcRepos")) null else j.optInt("fcRepos"),
                    sommeilMin = if (j.isNull("sommeilMin")) null else j.optInt("sommeilMin"),
                    poidsKg = if (j.isNull("poidsKg")) null else j.optDouble("poidsKg"),
                    masseGrasse = if (j.isNull("masseGrasse")) null else j.optDouble("masseGrasse"),
                    etages = if (j.isNull("etages")) null else j.optInt("etages")
                )
            }
            if (aJour.isNotEmpty()) dao.upsertJours(aJour)

            val dejaActes = dao.actesOnce().map { "${it.dent}|${it.type}|${it.date}" }.toSet()
            val dents = racine.optJSONArray("dents") ?: JSONArray()
            for (i in 0 until dents.length()) {
                val a = dents.getJSONObject(i)
                if ("${a.optString("dent")}|${a.optString("type")}|${a.optString("date")}" in dejaActes) continue
                dao.insererActe(
                    ActeDentaire(
                        dent = a.optString("dent"),
                        type = a.optString("type"),
                        date = a.optString("date"),
                        note = a.optString("note"),
                        prochainControle = if (a.isNull("prochainControle")) null else a.optString("prochainControle")
                    )
                )
            }
            val dejaVaccins = dao.vaccinsOnce().map { "${it.code}|${it.date}" }.toSet()
            val vaccins = racine.optJSONArray("vaccins") ?: JSONArray()
            for (i in 0 until vaccins.length()) {
                val v = vaccins.getJSONObject(i)
                if ("${v.optString("code")}|${v.optString("date")}" in dejaVaccins) continue
                dao.insererVaccin(
                    VaccinActe(
                        code = v.optString("code"), nom = v.optString("nom"), date = v.optString("date"),
                        rappelPrevu = if (v.isNull("rappelPrevu")) null else v.optString("rappelPrevu"),
                        note = v.optString("note")
                    )
                )
            }

            ResultatImport(true, "$importes prélèvement(s), $analyses analyse(s) importés.", null, analyses)
        }
}
