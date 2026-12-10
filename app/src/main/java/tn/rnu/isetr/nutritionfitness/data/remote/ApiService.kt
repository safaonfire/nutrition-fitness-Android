package tn.rnu.isetr.nutritionfitness.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.POST
import retrofit2.http.PUT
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
}
