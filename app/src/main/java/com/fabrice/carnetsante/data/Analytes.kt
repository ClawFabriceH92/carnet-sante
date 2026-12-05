package com.fabrice.carnetsante.data

/** Une analyse de référence : code stable, nom affiché, unité usuelle, alias lus dans les PDF. */
data class Analyte(
    val code: String,
    val nom: String,
    val categorie: String,
    val unite: String,
    val alias: List<String>
)

/**
 * Catalogue des analyses courantes d'un compte rendu français.
 * Les alias sont comparés en minuscules, sans accents (voir ResultatParser.normaliser).
 * L'ordre compte : l'alias le plus long est testé en premier, donc « cholesterol ldl »
 * passe avant « cholesterol ».
 */
object Analytes {

    val tous: List<Analyte> = listOf(
        // Hémogramme
        Analyte("HB", "Hémoglobine", "Hémogramme", "g/dL", listOf("hemoglobine", "hb")),
        Analyte("HT", "Hématocrite", "Hémogramme", "%", listOf("hematocrite", "ht")),
        Analyte("VGM", "Volume globulaire moyen", "Hémogramme", "fL", listOf("volume globulaire moyen", "vgm", "ccmh")),
        Analyte("CCMH", "CCMH", "Hémogramme", "g/dL", listOf("ccmh", "concentration corpusculaire moyenne")),
        Analyte("GB", "Leucocytes", "Hémogramme", "G/L", listOf("leucocytes", "globules blancs", "gb")),
        Analyte("PNN", "Neutrophiles", "Hémogramme", "G/L", listOf("neutrophiles", "polynucleaires neutrophiles", "pnn")),
        Analyte("LYMPH", "Lymphocytes", "Hémogramme", "G/L", listOf("lymphocytes")),
        Analyte("MONO", "Monocytes", "Hémogramme", "G/L", listOf("monocytes")),
        Analyte("EOS", "Éosinophiles", "Hémogramme", "G/L", listOf("eosinophiles")),
        Analyte("BASO", "Basophiles", "Hémogramme", "G/L", listOf("basophiles")),
        Analyte("PLQ", "Plaquettes", "Hémogramme", "G/L", listOf("plaquettes", "plq")),
        // Métabolisme glucidique
        Analyte("GLY", "Glycémie à jeun", "Métabolisme", "g/L", listOf("glycemie a jeun", "glycemie", "glucose")),
        Analyte("HBA1C", "HbA1c", "Métabolisme", "%", listOf("hemoglobine glyquee", "hba1c", "hb a1c")),
        Analyte("INS", "Insuline à jeun", "Métabolisme", "µUI/mL", listOf("insuline")),
        // Lipides
        Analyte("CT", "Cholestérol total", "Lipides", "g/L", listOf("cholesterol total", "cholesterol")),
        Analyte("HDL", "HDL cholestérol", "Lipides", "g/L", listOf("hdl cholesterol", "cholesterol hdl", "hdl")),
        Analyte("LDL", "LDL cholestérol", "Lipides", "g/L", listOf("ldl cholesterol", "cholesterol ldl", "ldl")),
        Analyte("TG", "Triglycérides", "Lipides", "g/L", listOf("triglycerides", "tg")),
        Analyte("APOB", "Apolipoprotéine B", "Lipides", "g/L", listOf("apolipoproteine b", "apob", "apo b")),
        Analyte("LPA", "Lipoprotéine (a)", "Lipides", "nmol/L", listOf("lipoproteine (a)", "lipoproteine a", "lp(a)")),
        // Foie
        Analyte("ASAT", "ASAT (TGO)", "Foie", "UI/L", listOf("asat", "tgo", "transaminase glutamo oxalacetique")),
        Analyte("ALAT", "ALAT (TGP)", "Foie", "UI/L", listOf("alat", "tgp", "transaminase glutamo pyruvique")),
        Analyte("GGT", "Gamma GT", "Foie", "UI/L", listOf("gamma gt", "gamma glutamyl transferase", "ggt")),
        Analyte("PAL", "Phosphatases alcalines", "Foie", "UI/L", listOf("phosphatases alcalines", "pal")),
        Analyte("BILI", "Bilirubine totale", "Foie", "mg/L", listOf("bilirubine totale", "bilirubine")),
        Analyte("ALB", "Albumine", "Foie", "g/L", listOf("albumine")),
        Analyte("PROT", "Protéines totales", "Foie", "g/L", listOf("proteines totales", "proteines")),
        // Rein
        Analyte("CREA", "Créatinine", "Rein", "mg/L", listOf("creatinine")),
        Analyte("DFG", "Débit de filtration glomérulaire", "Rein", "mL/min/1,73m²", listOf("debit de filtration glomerulaire", "dfg", "clairance")),
        Analyte("UREE", "Urée", "Rein", "g/L", listOf("uree")),
        Analyte("AURIQUE", "Acide urique", "Rein", "mg/L", listOf("acide urique", "urate")),
        // Inflammation
        Analyte("CRP", "CRP", "Inflammation", "mg/L", listOf("crp", "proteine c reactive")),
        Analyte("VS", "Vitesse de sédimentation", "Inflammation", "mm", listOf("vitesse de sedimentation", "vs")),
        Analyte("FERRITINE", "Ferritine", "Fer", "µg/L", listOf("ferritine")),
        Analyte("FER", "Fer sérique", "Fer", "µmol/L", listOf("fer serique", "fer")),
        Analyte("TRANSF", "Transferrine", "Fer", "g/L", listOf("transferrine", "coefficient de saturation")),
        // Thyroïde et hormones
        Analyte("TSH", "TSH", "Endocrinologie", "mUI/L", listOf("tsh", "thyreostimuline")),
        Analyte("T4L", "T4 libre", "Endocrinologie", "pmol/L", listOf("t4 libre", "ft4", "thyroxine libre")),
        Analyte("T3L", "T3 libre", "Endocrinologie", "pmol/L", listOf("t3 libre", "ft3")),
        Analyte("TESTO", "Testostérone", "Endocrinologie", "ng/mL", listOf("testosterone")),
        Analyte("CORTISOL", "Cortisol", "Endocrinologie", "µg/L", listOf("cortisol")),
        Analyte("PSA", "PSA total", "Endocrinologie", "ng/mL", listOf("psa totale", "psa total", "psa")),
        // Vitamines et minéraux
        Analyte("VITD", "Vitamine D (25-OH)", "Vitamines", "ng/mL", listOf("vitamine d", "25 oh vitamine d", "25-oh-d")),
        Analyte("B12", "Vitamine B12", "Vitamines", "pg/mL", listOf("vitamine b12", "b12", "cobalamine")),
        Analyte("FOLATES", "Folates", "Vitamines", "ng/mL", listOf("folates", "acide folique")),
        Analyte("CALCIUM", "Calcium", "Minéraux", "mg/L", listOf("calcium")),
        Analyte("PHOSPHORE", "Phosphore", "Minéraux", "mg/L", listOf("phosphore")),
        Analyte("MAGNESIUM", "Magnésium", "Minéraux", "mg/L", listOf("magnesium")),
        Analyte("SODIUM", "Sodium", "Minéraux", "mmol/L", listOf("sodium", "natremie")),
        Analyte("POTASSIUM", "Potassium", "Minéraux", "mmol/L", listOf("potassium", "kaliemie")),
        Analyte("ZINC", "Zinc", "Minéraux", "µmol/L", listOf("zinc")),
        // Enzymes et divers
        Analyte("CPK", "Créatine phosphokinase", "Enzymes", "UI/L", listOf("creatine phosphokinase", "cpk", "ck")),
        Analyte("LDH", "Lactate déshydrogénase", "Enzymes", "UI/L", listOf("lactate deshydrogenase", "ldh")),
        Analyte("AMYLASE", "Amylase", "Enzymes", "UI/L", listOf("amylase")),
        Analyte("LIPASE", "Lipase", "Enzymes", "UI/L", listOf("lipase")),
        Analyte("HOMOCYS", "Homocystéine", "Divers", "µmol/L", listOf("homocysteine")),
        Analyte("IGE", "IgE totales", "Divers", "kUI/L", listOf("ige totales", "ige"))
    )

    private val parAlias: List<Pair<Regex, Analyte>> = tous
        .flatMap { a -> a.alias.map { it to a } }
        .sortedByDescending { it.first.length }
        .map { (alias, analyte) ->
            // Bornes de mot obligatoires : « hb » ne doit pas se déclencher dans « thb »,
            // « fer » ne doit pas manger « ferritine ».
            Regex("(?<![a-z0-9])" + Regex.escape(alias) + "(?![a-z0-9])") to analyte
        }

    fun parCode(code: String): Analyte? = tous.firstOrNull { it.code == code }

    /** Recherche l'analyse la plus spécifique dont un alias apparaît dans la ligne normalisée. */
    fun chercher(ligneNorm: String): Pair<Analyte, Int>? {
        for ((motif, analyte) in parAlias) {
            val m = motif.find(ligneNorm) ?: continue
            return analyte to m.range.last + 1
        }
        return null
    }

    /** Analyses calculées, jamais lues dans un PDF. */
    val calculees = mapOf(
        "HOMA" to "HOMA-IR",
        "NONHDL" to "Cholestérol non-HDL"
    )
}
