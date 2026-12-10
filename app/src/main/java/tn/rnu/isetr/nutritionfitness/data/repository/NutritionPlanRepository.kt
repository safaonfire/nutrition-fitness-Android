package tn.rnu.isetr.nutritionfitness.data.repository

import retrofit2.Response
import tn.rnu.isetr.nutritionfitness.data.remote.ApiService
import tn.rnu.isetr.nutritionfitness.data.remote.PlanNutritionnelResponse
import tn.rnu.isetr.nutritionfitness.model.Resource

/**
 * Repository de consultation du plan nutritionnel hebdomadaire attribué
 * par le nutritionniste (endpoint client : GET /api/clients/plan).
 */
class NutritionPlanRepository(
    private val api: ApiService
) {

    /**
     * Récupère le dernier plan attribué au client connecté.
     * Si aucun plan n'existe, la réponse contient "plan": null et le
     * repository retourne un succès porteur de `null` (état vide).
     */
    suspend fun fetchMonPlan(): Resource<PlanNutritionnelResponse?> {
        return try {
            val response: Response<PlanNutritionnelResponse> = api.getMonPlanNutritionnel()
            if (response.isSuccessful) {
                val body = response.body()
                if (body == null || !body.hasPlan()) {
                    // Aucun plan attribué : état vide, pas une erreur.
                    Resource.Success(null, message = body?.message)
                } else {
                    Resource.Success(body)
                }
            } else {
                NetworkErrorParser.toHttpError(
                    response,
                    fallback = "Impossible de récupérer votre plan nutritionnel."
                )
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }
}
