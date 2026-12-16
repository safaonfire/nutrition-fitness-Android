package tn.rnu.isetr.nutritionfitness.data.remote

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {
    @POST("api/auth/register")
    suspend fun register(@Body request: RegisterRequest): Response<AuthResponse>

    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): Response<AuthResponse>

    @POST("api/auth/google")
    suspend fun loginWithGoogle(
        @Body request: GoogleLoginRequest
    ): Response<AuthResponse>

    @POST("api/auth/logout")
    suspend fun logout(): Response<ApiMessageResponse>

    @GET("api/clients/profil")
    suspend fun getProfile(): Response<UserProfileResponse>

    @PUT("api/clients/profil")
    suspend fun updateProfile(@Body request: ProfileRequest): Response<UserProfileResponse>

    @POST("api/auth/forgot-password")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequest): Response<ApiMessageResponse>

    @GET("api/auth/reset-password")
    suspend fun checkResetToken(@Query("token") token: String): Response<ApiMessageResponse>

    @POST("api/auth/reset-password")
    suspend fun resetPassword(@Body request: ResetPasswordRequest): Response<ApiMessageResponse>

    @DELETE("api/clients/profil")
    suspend fun deleteAccount(): Response<ApiMessageResponse>

    @HTTP(method = "DELETE", path = "api/auth/account", hasBody = true)
    suspend fun deleteAccountWithPassword(@Body request: DeleteAccountRequest): Response<ApiMessageResponse>

    /**
     * Récupère le plan nutritionnel le plus récent attribué au client connecté.
     * Requiert le cookie de session JSESSIONID obtenu lors du login.
     */
    @GET("api/clients/plan")
    suspend fun getMonPlanNutritionnel(): Response<PlanNutritionnelResponse>

    /**
     * Récupère les séances sportives assignées au client connecté par son coach.
     * Requiert le cookie de session JSESSIONID obtenu lors du login.
     */
    @GET("api/clients/seances")
    suspend fun getMesSeances(): Response<List<SeanceDto>>

    // ── Messagerie Client ────────────────────────────────────────────────────

    @GET("api/client/professionnels")
    suspend fun getMesProfessionnels(): Response<List<ProfessionnelDto>>

    @GET("api/client/messages/{proId}")
    suspend fun getConversation(@Path("proId") proId: Int): Response<List<MessageDto>>

    @POST("api/client/messages/{proId}")
    suspend fun envoyerMessage(
        @Path("proId") proId: Int,
        @Body request: EnvoyerMessageRequest
    ): Response<MessageDto>

    @GET("api/client/messages/{proId}/nonlus")
    suspend fun getNonLus(@Path("proId") proId: Int): Response<NonLusResponse>

    @POST("api/client/messages/{proId}/marquer-lus")
    suspend fun marquerLus(@Path("proId") proId: Int): Response<ApiMessageResponse>

    // ── Suivi sportif :JsonObject brut, parsing tolérant dans les Repositories ──

    // US19 — catalogue d'exercices (recherche nom + filtre niveau)
    // Le backend renvoie un tableau JSON [...] à la racine → List<ExerciceCatalogueDto>
    @GET("api/clients/exercices")
    suspend fun getExercices(
        @Query("search") search: String? = null,
        @Query("niveau") niveau: String? = null
    ): Response<List<ExerciceCatalogueDto>>

    // US20 — journal personnel d'activités
    @POST("api/clients/activites")
    suspend fun addActivite(@Body request: ActiviteRequest): Response<JsonElement>

    @PUT("api/clients/activites/{id}")
    suspend fun updateActivite(@Path("id") id: Int, @Body request: ActiviteRequest): Response<JsonElement>

    @DELETE("api/clients/activites/{id}")
    suspend fun deleteActivite(@Path("id") id: Int): Response<JsonElement>

    // US22 — historique sportif filtrable par période
    @GET("api/clients/activites")
    suspend fun getActivites(
        @Query("debut") debut: String? = null,
        @Query("fin") fin: String? = null
    ): Response<JsonElement>

    // US37 — saisie de poids + statistiques
    @POST("api/clients/poids")
    suspend fun addPoids(@Body request: PoidsRequest): Response<JsonElement>

    @GET("api/clients/statistiques/poids")
    suspend fun getStatistiquesPoids(@Query("jours") jours: Int): Response<JsonElement>

    @GET("api/clients/statistiques/calories")
    suspend fun getStatistiquesCalories(@Query("jours") jours: Int): Response<JsonElement>

    @GET("api/clients/statistiques")
    suspend fun getStatistiques(@Query("jours") jours: Int): Response<JsonElement>

    // US38 — historique consolidé + comparaison de deux périodes
    @GET("api/clients/historique")
    suspend fun getHistorique(
        @Query("debut") debut: String? = null,
        @Query("fin") fin: String? = null
    ): Response<JsonElement>

    @GET("api/clients/progres/comparaison")
    suspend fun getComparaison(
        @Query("p1debut") p1debut: String,
        @Query("p1fin") p1fin: String,
        @Query("p2debut") p2debut: String,
        @Query("p2fin") p2fin: String
    ): Response<JsonElement>

    /**
     * Analyse IA d'un repas : envoie une photo (depuis la galerie) au backend,
     * qui la transmet au workflow n8n et renvoie le JSON nutritionnel.
     */
    @Multipart
    @POST("api/client/analyze-food")
    suspend fun analyzeFood(
        @Part image: MultipartBody.Part
    ): Response<FoodAnalysisResponse>
}
