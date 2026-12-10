package tn.rnu.isetr.nutritionfitness.data.repository

import tn.rnu.isetr.nutritionfitness.data.remote.ApiService
import tn.rnu.isetr.nutritionfitness.data.remote.SeanceDto
import tn.rnu.isetr.nutritionfitness.model.Resource

/**
 * Repository dédié aux séances sportives assignées au client par son coach.
 * Endpoint : GET /api/clients/seances (session JSESSIONID du client connecté).
 */
class SeanceRepository(private val api: ApiService) {

    suspend fun fetchMesSeances(): Resource<List<SeanceDto>> {
        return try {
            val response = api.getMesSeances()
            if (response.isSuccessful) {
                val list = response.body() ?: emptyList()
                Resource.Success(list)
            } else {
                NetworkErrorParser.toHttpError(
                    response,
                    fallback = "Impossible de récupérer vos séances."
                )
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }
}
