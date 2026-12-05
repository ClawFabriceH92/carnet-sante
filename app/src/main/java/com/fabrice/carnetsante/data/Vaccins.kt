package com.fabrice.carnetsante.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Un acte vaccinal enregistré (une injection, une date). */
@Entity(tableName = "vaccins")
data class VaccinActe(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val nom: String,
    val date: String,
    val rappelPrevu: String? = null,
    val note: String = ""
)

/**
 * Catalogue des vaccinations de l'adulte, repris du « Calendrier des vaccinations
 * et recommandations vaccinales 2026 » (ministère chargé de la Santé, avril 2026),
 * tableau 4.2 « vaccinations recommandées chez les adultes ».
 *
 * L'ANSES n'est pas l'auteur de ce calendrier : elle rend des avis sur des vaccins
 * précis. Les règles ci-dessous sont donc celles du calendrier officiel, et le
 * lien de la source est affiché dans l'app.
 */
data class VaccinRef(
    val code: String,
    val nom: String,
    val detail: String,
    /** Rappel tous les N ans, null si dose unique ou schéma particulier. */
    val intervalleAnnees: Int? = null,
    /** Âge à partir duquel la vaccination est recommandée sans condition. */
    val ageRecommande: Int? = null,
    /** Nombre de doses du schéma initial. */
    val doses: Int = 1,
    val espacementMois: Int? = null
)

object Vaccins {

    const val SOURCE_NOM = "Calendrier des vaccinations 2026, ministère de la Santé"
    const val SOURCE_URL = "https://sante.gouv.fr/IMG/pdf/2026_07_calendrier_vaccinal-2026_a4_93p_v11.pdf"
    const val SOURCE_CONSULTEE = "2026-12-05"

    val catalogue: List<VaccinRef> = listOf(
        VaccinRef(
            "DTCP", "Diphtérie, tétanos, poliomyélite, coqueluche (dTcaP)",
            "Rappels à 25, 45 et 65 ans, puis tous les 10 ans (75, 85…).",
            intervalleAnnees = 10, doses = 1
        ),
        VaccinRef(
            "GRIPPE", "Grippe saisonnière",
            "Une dose chaque automne à partir de 65 ans, ou avant en cas de comorbidité.",
            intervalleAnnees = 1, ageRecommande = 65
        ),
        VaccinRef(
            "PNEUMO", "Pneumocoque",
            "Une dose de VPC20 ou VPC21 à partir de 65 ans.",
            ageRecommande = 65, doses = 1
        ),
        VaccinRef(
            "ZONA", "Zona (Shingrix)",
            "Deux doses espacées de 2 mois à partir de 65 ans.",
            ageRecommande = 65, doses = 2, espacementMois = 2
        ),
        VaccinRef(
            "VRS", "Virus respiratoire syncytial (VRS)",
            "Une dose à partir de 75 ans (Abrysvo, Arexvy ou mResvia).",
            ageRecommande = 75, doses = 1
        ),
        VaccinRef(
            "COVID", "Covid-19",
            "Une dose annuelle à l'automne à partir de 65 ans, au printemps en plus pour les 80 ans et plus.",
            intervalleAnnees = 1, ageRecommande = 65
        ),
        VaccinRef(
            "ROR", "Rougeole, oreillons, rubéole",
            "Deux doses au total pour les personnes nées depuis 1980.",
            doses = 2, espacementMois = 1
        ),
        VaccinRef(
            "HEPB", "Hépatite B",
            "Trois doses (0, 1 et 6 mois) en rattrapage ou en cas de risque particulier.",
            doses = 3, espacementMois = 1
        ),
        VaccinRef(
            "HEPA", "Hépatite A",
            "Deux doses (0 et 6 mois) en cas d'exposition à un risque particulier.",
            doses = 2, espacementMois = 6
        ),
        VaccinRef(
            "MENACWY", "Méningocoques ACWY",
            "Une dose entre 15 et 24 ans, ou au contact d'un cas.",
            doses = 1
        ),
        VaccinRef(
            "HPV", "Papillomavirus humains",
            "Rattrapage à trois doses jusqu'à 26 ans révolus.",
            doses = 3, espacementMois = 2
        ),
        VaccinRef(
            "FIEW", "Fièvre jaune (voyage)",
            "Vaccination exigée pour certains pays ; validité à vie depuis 2016.",
            doses = 1
        )
    )

    fun ref(code: String): VaccinRef? = catalogue.firstOrNull { it.code == code }

    enum class Etat { A_JOUR, RAPPEL_A_FAIRE, A_COMMENCER, NON_RENSEIGNE, RECOMMANDE_A_PARTIR_DE }

    data class Statut(
        val ref: VaccinRef,
        val etat: Etat,
        val dernierActe: VaccinActe? = null,
        val echeance: LocalDate? = null
    ) {
        val libelle: String
            get() = when (etat) {
                Etat.A_JOUR -> echeance?.let {
                    "À jour jusqu'au " + it.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                } ?: "À jour"
                Etat.RAPPEL_A_FAIRE -> "Rappel à faire"
                Etat.A_COMMENCER -> "Schéma à compléter"
                Etat.NON_RENSEIGNE -> "Non renseigné"
                Etat.RECOMMANDE_A_PARTIR_DE ->
                    ref.ageRecommande?.let { "Recommandé à partir de $it ans" } ?: "Recommandé"
            }
    }

    /**
     * Statut d'un vaccin : rien n'est supposé. Sans acte enregistré, l'app dit
     * « non renseigné » (ou rappelle l'âge de recommandation) et ne prétend pas
     * savoir si la personne est vaccinée.
     */
    fun statut(ref: VaccinRef, actes: List<VaccinActe>, ageAnnees: Int?, aujourdHui: LocalDate = LocalDate.now()): Statut {
        val siens = actes.filter { it.code == ref.code }.mapNotNull { a ->
            runCatching { LocalDate.parse(a.date) }.getOrNull()?.let { it to a }
        }.sortedBy { it.first }

        if (siens.isEmpty()) {
            return if (ref.ageRecommande != null && ageAnnees != null && ageAnnees >= ref.ageRecommande) {
                Statut(ref, Etat.RECOMMANDE_A_PARTIR_DE)
            } else {
                Statut(ref, Etat.NON_RENSEIGNE)
            }
        }

        val dernier = siens.last()
        val echeance = ref.intervalleAnnees?.let { dernier.first.plusYears(it.toLong()) }
        return when {
            siens.size < ref.doses -> Statut(ref, Etat.A_COMMENCER, dernier.second, echeance)
            echeance != null && echeance.isBefore(aujourdHui) -> Statut(ref, Etat.RAPPEL_A_FAIRE, dernier.second, echeance)
            else -> Statut(ref, Etat.A_JOUR, dernier.second, echeance)
        }
    }

    fun tousLesStatuts(actes: List<VaccinActe>, ageAnnees: Int?): List<Statut> =
        catalogue.map { statut(it, actes, ageAnnees) }

    /** Prochaine échéance à venir ou dépassée, la plus proche d'abord. */
    fun prochaineEcheance(statuts: List<Statut>, aujourdHui: LocalDate = LocalDate.now()): Statut? =
        statuts.filter { it.echeance != null }
            .minByOrNull { Math.abs(ChronoUnit.DAYS.between(aujourdHui, it.echeance)) }
}
