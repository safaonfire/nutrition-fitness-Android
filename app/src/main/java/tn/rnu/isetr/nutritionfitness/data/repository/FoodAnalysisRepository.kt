package tn.rnu.isetr.nutritionfitness.data.repository

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import tn.rnu.isetr.nutritionfitness.data.remote.ApiService
import tn.rnu.isetr.nutritionfitness.data.remote.FoodAnalysisResponse
import tn.rnu.isetr.nutritionfitness.model.Resource

/**
 * Repository d'analyse IA d'un repas à partir d'une photo
 * (POST /api/client/analyze-food, multipart "image").
 */
class FoodAnalysisRepository(
    private val api: ApiService
) {

    suspend fun analyserRepas(
        imageBytes: ByteArray,
        fileName: String = "repas.jpg"
    ): Resource<FoodAnalysisResponse> {
        return try {
            val corps = imageBytes.toRequestBody("image/jpeg".toMediaType())
            val partie = MultipartBody.Part.createFormData("image", fileName, corps)
            val response: Response<FoodAnalysisResponse> = api.analyzeFood(partie)
            if (response.isSuccessful) {
                val body = response.body()
                if (body == null) {
                    Resource.Error("L'analyse n'a renvoyé aucun résultat.")
                } else {
                    Resource.Success(body)
                }
            } else {
                NetworkErrorParser.toHttpError(
                    response,
                    fallback = "Impossible d'analyser votre image. Réessayez."
                )
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }
}
