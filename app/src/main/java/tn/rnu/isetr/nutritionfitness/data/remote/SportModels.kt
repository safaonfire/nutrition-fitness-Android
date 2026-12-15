package tn.rnu.isetr.nutritionfitness.data.remote

import com.google.gson.annotations.SerializedName
import java.time.LocalDateTime

// ---------------------------------------------------------------------------
// US19 — Catalogue d'exercices (GET /api/clients/exercices)
// ---------------------------------------------------------------------------

data class ExerciceCatalogueDto(
    val id: Int = 0,
    val nom: String = "",
    val niveau: String? = null,
    val description: String? = null,
    val musclesCibles: String? = null,
    val series: Int? = null,
    val repetitions: Int? = null,
    val dureeEstimeeMinutes: Int? = null,
    val intensite: String? = null,
    val photo: String? = null,
    val kcalReference30min: Double = 0.0
)

// ---------------------------------------------------------------------------
// US20 — Journal d'activités personnel
// ---------------------------------------------------------------------------

data class ActiviteRequest(
    val nom: String? = null,
    val exerciceId: Int? = null,
    val date: String? = null,          // "AAAA-MM-JJ" (non future)
    val dureeMinutes: Int? = null,     // > 0
    val intensite: String? = null      // FAIBLE | MODEREE | ELEVEE
)

data class ActiviteDto(
    val id: Int? = null,
    val nom: String? = null,
    val exerciceId: Int? = null,
    @SerializedName(value = "exerciceNom", alternate = ["exercice"])
    val exerciceNom: String? = null,
    val date: LocalDateTime? = null,
    val dureeMinutes: Int? = null,
    val intensite: String? = null,
    val calories: Double? = null
)

/** Page du journal renvoyée par GET /api/clients/activites?debut=&fin= */
data class JournalActivites(
    val activites: List<ActiviteDto> = emptyList(),
    val totalMinutes: Int = 0,
    val totalCalories: Int = 0
)

// ---------------------------------------------------------------------------
// US37 — Statistiques (poids, courbe, barres)
// ---------------------------------------------------------------------------

data class PoidsRequest(
    val poids: Double,
    val date: String? = null,          // "AAAA-MM-JJ"
    val note: String? = null
)

data class PoidsPointDto(
    val date: LocalDateTime? = null,
    val poids: Double? = null
)

data class CaloriesPointDto(
    val date: LocalDateTime? = null,
    @SerializedName(value = "calories", alternate = ["caloriesDepensees", "kcal", "valeur"])
    val calories: Double? = null
)

/** Résultat consolidé de GET /api/clients/statistiques?jours= */
data class StatistiquesBundle(
    val objectif: String? = null,
    val poidsActuel: Double? = null,
    val courbePoids: List<PoidsPointDto> = emptyList(),
    val barresCalories: List<CaloriesPointDto> = emptyList(),
    val totalMinutes: Int? = null,
    val totalCalories: Int? = null
)

// ---------------------------------------------------------------------------
// US38 — Historique consolidé & comparaison de périodes
// ---------------------------------------------------------------------------

data class HistoriquePoidsEntree(
    val date: LocalDateTime? = null,
    val poids: Double? = null,
    val note: String? = null
)

data class ChangementObjectifDto(
    val date: LocalDateTime? = null,
    @com.google.gson.annotations.SerializedName(value = "ancien", alternate = ["ancienObjectif", "objectifPrecedent", "objectifAvant", "before", "previous"])
    val ancien: String? = null,
    @com.google.gson.annotations.SerializedName(value = "nouveau", alternate = ["nouvelObjectif", "nouvelObjectif", "objectifNouveau", "objectifApres", "after", "next", "current"])
    val nouveau: String? = null
)

data class HistoriqueBundle(
    val poids: List<HistoriquePoidsEntree> = emptyList(),
    val changementsObjectif: List<ChangementObjectifDto> = emptyList(),
    val activites: List<ActiviteDto> = emptyList()
)

data class ComparaisonResume(
    val poidsDebut: Double? = null,
    val poidsFin: Double? = null,
    val variationPoids: Double? = null,
    val nombreActivites: Int? = null,
    val minutesSportives: Int? = null,
    val caloriesDepensees: Double? = null
)

data class ComparaisonBundle(
    val periode1: ComparaisonResume? = null,
    val periode2: ComparaisonResume? = null
)
