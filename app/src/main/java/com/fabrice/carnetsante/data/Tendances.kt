package com.fabrice.carnetsante.data

/** Série d'un marqueur dans le temps, dans l'ordre chronologique. */
data class Tendance(
    val code: String,
    val nom: String,
    val unite: String,
    val points: List<PointMesure>
) {
    val dernier: PointMesure? get() = points.lastOrNull()
    val precedent: PointMesure? get() = points.dropLast(1).lastOrNull()
    val ecart: Double? get() = if (dernier != null && precedent != null) dernier!!.valeur - precedent!!.valeur else null
    val horsNorme: Boolean
        get() = dernier?.let { p ->
            (p.refMin != null && p.operateur != "<" && p.valeur < p.refMin) ||
                (p.refMax != null && p.operateur != ">" && p.valeur > p.refMax)
        } ?: false
}

object Tendances {

    /** Construit les séries à partir de tous les prélèvements, du plus ancien au plus récent. */
    suspend fun calculer(dao: Dao): List<Tendance> {
        val prelevements = dao.prelevementsOnce().sortedBy { it.date }
        if (prelevements.isEmpty()) return emptyList()
        val parCode = linkedMapOf<String, MutableList<PointMesure>>()
        val noms = mutableMapOf<String, Pair<String, String>>() // code -> nom, unité

        for (p in prelevements) {
            for (r in dao.resultatsDe(p.id)) {
                parCode.getOrPut(r.code) { mutableListOf() }
                    .add(PointMesure(p.date, r.valeur, r.refMin, r.refMax, r.operateur))
                noms[r.code] = r.nom to r.unite
            }
        }
        return parCode.map { (code, points) ->
            val (nom, unite) = noms[code] ?: (code to "")
            Tendance(code, nom, unite, points.sortedBy { it.date })
        }.sortedWith(compareByDescending<Tendance> { it.horsNorme }.thenBy { it.nom })
    }
}
