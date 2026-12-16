package tn.rnu.isetr.nutritionfitness.data.remote

import java.io.Serializable

// ---------------------------------------------------------------------------
// Requêtes API (contrats conservés avec le backend Spring Boot)
// ---------------------------------------------------------------------------

data class RegisterRequest(
    val nom: String,
    val prenom: String,
    val email: String,
    val numTel: String,
    val motDePasse: String,
    val dateNaissance: String,   // "YYYY-MM-DD"
    val sexe: String,
    val objectif: String,
    val poids: Double,
    val taille: Double
)

data class LoginRequest(val email: String, val motDePasse: String)
data class GoogleLoginRequest(val idToken: String)
data class ForgotPasswordRequest(val email: String)
data class ResetPasswordRequest(val token: String, val nouveauMotDePasse: String)

data class ProfileRequest(
    val nom: String,
    val prenom: String,
    val dateNaissance: String,   // "YYYY-MM-DD"
    val poids: Double,
    val taille: Double,
    val sexe: String,
    val objectif: String,
    val numTel: String = ""
)

data class DeleteAccountRequest(val motDePasse: String)

// ---------------------------------------------------------------------------
// Réponses API typées
// ---------------------------------------------------------------------------

data class AuthResponse(
    val message: String? = null,
    val token: String? = null,
    val email: String? = null,
    val nom: String? = null,
    val prenom: String? = null,
    val numTel: String? = null,
    val dateNaissance: String? = null,
    val poids: Double? = null,
    val taille: Double? = null,
    val sexe: String? = null,
    val objectif: String? = null
)

data class UserProfileResponse(
    val message: String? = null,
    val email: String? = null,
    val nom: String? = null,
    val prenom: String? = null,
    val numTel: String? = null,
    val dateNaissance: String? = null,
    val poids: Double? = null,
    val taille: Double? = null,
    val sexe: String? = null,
    val objectif: String? = null,
    val age: Int? = null
)

data class ApiMessageResponse(
    val message: String? = null,
    val valid: Boolean? = null
)

// ---------------------------------------------------------------------------
// Plan nutritionnel (consultation client mobile)
// ---------------------------------------------------------------------------

data class PlanNutritionnelResponse(
    val id: Int? = null,
    val titre: String? = null,
    val dateDebut: String? = null,          // "YYYY-MM-DD"
    val dateFin: String? = null,            // "YYYY-MM-DD"
    val kcalCible: Int? = null,
    val proteinesCible: Double? = null,
    val glucidesCible: Double? = null,
    val lipidesCible: Double? = null,
    val notes: String? = null,              // Recommandations du nutritionniste
    val dateCreation: String? = null,       // ISO-8601
    val objectif: ObjectifPlanDto? = null,
    val nutritionniste: NutritionnisteDto? = null,
    val repas: List<PlanRepasDto> = emptyList(),
    // Présent uniquement lorsque aucun plan n'existe :
    val message: String? = null,
    val plan: Any? = null
) {
    fun hasPlan(): Boolean = id != null
}

data class ObjectifPlanDto(
    val code: String? = null,
    val nomFr: String? = null
)

data class NutritionnisteDto(
    val id: Int? = null,
    val nom: String? = null,
    val prenom: String? = null
)

data class PlanRepasDto(
    val id: Int? = null,
    val jour: Int = 1,                      // 1 = Lundi ... 7 = Dimanche
    val typeRepas: String = "DEJEUNER",     // PETIT_DEJEUNER | DEJEUNER | DINER | COLLATION
    val nbPortions: Double = 1.0,
    val platId: Int? = null,
    val platNom: String = "",
    val platDescription: String? = null,
    val platInstructions: String? = null,
    val kcal: Double = 0.0,                 // Pour 1 portion
    val proteines: Double = 0.0,
    val glucides: Double = 0.0,
    val lipides: Double = 0.0,
    val fibres: Double? = null,
    val aliments: List<PlatAlimentDto> = emptyList()
)

data class PlatAlimentDto(
    val alimentId: Int? = null,
    val nom: String = "",
    val quantiteG: Double = 0.0,            // Quantité en grammes pour 1 portion
    val kcal: Double = 0.0,
    val proteines: Double = 0.0,
    val glucides: Double = 0.0,
    val lipides: Double = 0.0
)

// ---------------------------------------------------------------------------
// Messagerie Client <-> Professionnel
// ---------------------------------------------------------------------------

data class MessageDto(
    val id: Int = 0,
    val expediteur: String = "",            // "PRO" ou "CLIENT"
    val contenu: String = "",
    val dateEnvoi: String = "",             // ISO-8601 : "2026-11-13T14:22:00"
    val lu: Boolean = false,
    val proId: Int = 0,
    val clientId: Int = 0
)

data class EnvoyerMessageRequest(
    val contenu: String
)

data class NonLusResponse(
    val nonLus: Int = 0
)

data class ProfessionnelDto(
    val id: Int? = null,
    val proId: Int? = null,
    val nom: String? = null,
    val prenom: String? = null,
    val type: String? = null,
    val role: String? = null,
    val specialite: String? = null
)

data class ConversationResume(
    val proId: Int,
    val proNom: String,
    val proType: String,                    // "nutritionniste" ou "coach"
    val nonLus: Int = 0,
    val dernierMessage: String? = null,
    val dateDernier: String? = null
)

// ---------------------------------------------------------------------------
// Séances sportives (consultation client mobile — GET /api/clients/seances)
// ---------------------------------------------------------------------------

data class SeanceDto(
    val id: Int = 0,
    val nom: String = "",
    val description: String? = null,
    val dureeMinutes: Int? = null,
    val dateCreation: String? = null,
    val dateModification: String? = null,
    val exercices: List<ExerciceDto> = emptyList()
) : Serializable

data class ExerciceDto(
    val id: Int = 0,
    val nom: String = "",
    val niveau: String? = null,             // debutant | intermediaire | avance
    val description: String? = null,
    val musclesCibles: String? = null,
    val positionDepart: String? = null,
    val etapes: String? = null,
    val series: Int? = null,
    val repetitions: Int? = null,
    val dureeSecondes: Int? = null,
    val reposSecondes: Int? = null,
    val dureeEstimeeMinutes: Int? = null,
    val intensite: String? = null,          // faible | moderee | elevee
    val photo: String? = null
) : Serializable

// ---------------------------------------------------------------------------
// Analyse IA d'un repas depuis une photo (POST /api/client/analyze-food)
// Réponse produite par le workflow n8n, clé "image" en multipart.
// ---------------------------------------------------------------------------

data class FoodAnalysisResponse(
    val success: Boolean? = null,
    val is_food: Boolean? = null,
    val meal_name: String? = null,
    val description: String? = null,
    val estimated: Boolean? = null,
    val confidence: Double? = null,
    val total_weight_g: Double? = null,
    val total_nutrition: FoodAnalysisTotals? = null,
    val foods: List<FoodAnalysisItem> = emptyList(),
    val possible_allergens: List<String> = emptyList(),
    val uncertainties: List<String> = emptyList(),
    val error: String? = null,
    val message: String? = null
)

data class FoodAnalysisTotals(
    val calories: Double? = null,
    val protein_g: Double? = null,
    val carbs_g: Double? = null,
    val fat_g: Double? = null,
    val fiber_g: Double? = null,
    val sugar_g: Double? = null,
    val saturated_fat_g: Double? = null,
    val sodium_mg: Double? = null,
    val cholesterol_mg: Double? = null
)

data class FoodAnalysisItem(
    val name: String = "",
    val estimated_weight_g: Double? = null,
    val calories: Double? = null,
    val protein_g: Double? = null,
    val carbs_g: Double? = null,
    val fat_g: Double? = null,
    val fiber_g: Double? = null,
    val sugar_g: Double? = null,
    val saturated_fat_g: Double? = null,
    val sodium_mg: Double? = null,
    val cholesterol_mg: Double? = null,
    val cooking_method: String? = null
)
