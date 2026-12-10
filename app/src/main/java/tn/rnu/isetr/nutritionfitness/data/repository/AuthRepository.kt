package tn.rnu.isetr.nutritionfitness.data.repository

import kotlinx.coroutines.flow.Flow
import tn.rnu.isetr.nutritionfitness.data.local.SessionStore
import tn.rnu.isetr.nutritionfitness.data.local.UserDao
import tn.rnu.isetr.nutritionfitness.data.local.UserEntity
import tn.rnu.isetr.nutritionfitness.data.remote.ApiService
import tn.rnu.isetr.nutritionfitness.data.remote.AuthResponse
import tn.rnu.isetr.nutritionfitness.data.remote.ForgotPasswordRequest
import tn.rnu.isetr.nutritionfitness.data.remote.GoogleLoginRequest
import tn.rnu.isetr.nutritionfitness.data.remote.LoginRequest
import tn.rnu.isetr.nutritionfitness.data.remote.RegisterRequest
import tn.rnu.isetr.nutritionfitness.data.remote.ResetPasswordRequest
import tn.rnu.isetr.nutritionfitness.data.remote.RetrofitClient
import tn.rnu.isetr.nutritionfitness.model.Resource

/**
 * Repository dédié exclusivement à l'authentification et à la gestion de session
 * (API Retrofit + persistance Room UserEntity & SharedPreferences).
 */
class AuthRepository(
    private val api: ApiService,
    private val userDao: UserDao,
    private val sessionPreferences: SessionStore,
    private val clearCookies: () -> Unit = { RetrofitClient.clearCookies() }
) {

    val authenticatedUser: Flow<UserEntity?> = userDao.observeAuthenticatedUser()

    suspend fun login(email: String, password: String): Resource<UserEntity> {
        return try {
            val response = api.login(LoginRequest(email, password))
            if (response.isSuccessful) {
                val user = persistAuthenticatedUser(response.body(), fallbackEmail = email)
                Resource.Success(user)
            } else {
                NetworkErrorParser.toHttpError(response)
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    suspend fun loginWithGoogle(idToken: String): Resource<UserEntity> {
        return try {
            val response = api.loginWithGoogle(GoogleLoginRequest(idToken))
            if (response.isSuccessful) {
                val user = persistAuthenticatedUser(response.body(), fallbackEmail = "")
                Resource.Success(user)
            } else {
                NetworkErrorParser.toHttpError(response)
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    suspend fun register(request: RegisterRequest): Resource<String> {
        return try {
            val response = api.register(request)
            if (response.isSuccessful) {
                val msg = response.body()?.message?.takeIf { it.isNotBlank() }
                    ?: "Compte créé avec succès. Veuillez vous connecter."
                Resource.Success(msg, message = msg)
            } else {
                NetworkErrorParser.toHttpError(response)
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    suspend fun forgotPassword(email: String): Resource<String> {
        return try {
            val response = api.forgotPassword(ForgotPasswordRequest(email))
            if (response.isSuccessful) {
                val msg = "Un lien de réinitialisation a été envoyé à $email."
                Resource.Success(msg, message = msg)
            } else {
                val httpErr = NetworkErrorParser.toHttpError(response)
                val msg = httpErr.message
                val friendly = if (
                    response.code() == 404 ||
                    msg.contains("n'existe pas", ignoreCase = true) ||
                    msg.contains("non existant", ignoreCase = true) ||
                    msg.contains("not found", ignoreCase = true)
                ) {
                    "Cet e-mail n'existe pas."
                } else {
                    "Échec de l'envoi : $msg"
                }
                Resource.Error(friendly)
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    suspend fun resetPassword(token: String, newPassword: String, checkTokenFirst: Boolean = false): Resource<String> {
        return try {
            if (checkTokenFirst) {
                val check = api.checkResetToken(token)
                if (!check.isSuccessful) {
                    return mapResetError(check.code(), NetworkErrorParser.toHttpError(check).message)
                }
            }
            val response = api.resetPassword(ResetPasswordRequest(token, newPassword))
            if (response.isSuccessful) {
                val msg = "Mot de passe réinitialisé avec succès !"
                Resource.Success(msg, message = msg)
            } else {
                mapResetError(response.code(), NetworkErrorParser.toHttpError(response).message)
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    suspend fun logout(): Resource<Unit> {
        var warningMessage: String? = null
        try {
            val response = api.logout()
            if (!response.isSuccessful) {
                warningMessage = NetworkErrorParser.toHttpError(response).message
            }
        } catch (_: Exception) {
            // On nettoie toujours la session locale même si le serveur est injoignable
        }
        invalidateLocalSession()
        return Resource.Success(Unit, message = warningMessage)
    }

    suspend fun deleteAccount(): Resource<Unit> {
        return try {
            val response = api.deleteAccount()
            if (response.isSuccessful) {
                invalidateLocalSession()
                Resource.Success(Unit)
            } else {
                val err = NetworkErrorParser.toHttpError(response)
                if (err.isUnauthorized) invalidateLocalSession()
                err
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    suspend fun invalidateLocalSession() {
        userDao.clearUsers()
        sessionPreferences.clearSession()
        clearCookies()
    }

    private suspend fun persistAuthenticatedUser(body: AuthResponse?, fallbackEmail: String): UserEntity {
        val existing = userDao.getCurrentUser()
        val email = body?.email?.takeIf { it.isNotBlank() }
            ?: fallbackEmail.ifBlank { existing?.email.orEmpty() }
        val token = body?.token?.takeIf { it.isNotBlank() }
            ?: RetrofitClient.COOKIE_SESSION_MARKER

        val user = UserEntity(
            id = 1,
            email = email,
            nom = body?.nom?.takeIf { it.isNotBlank() } ?: existing?.nom.orEmpty(),
            prenom = body?.prenom?.takeIf { it.isNotBlank() } ?: existing?.prenom.orEmpty(),
            numTel = body?.numTel?.takeIf { it.isNotBlank() } ?: existing?.numTel.orEmpty(),
            dateNaissance = body?.dateNaissance?.takeIf { it.isNotBlank() } ?: existing?.dateNaissance.orEmpty(),
            poids = body?.poids ?: existing?.poids ?: 0.0,
            taille = body?.taille ?: existing?.taille ?: 0.0,
            sexe = body?.sexe?.takeIf { it.isNotBlank() } ?: existing?.sexe?.ifBlank { "HOMME" } ?: "HOMME",
            objectif = body?.objectif?.takeIf { it.isNotBlank() }
                ?: existing?.objectif?.ifBlank { "perdre_poids" }
                ?: "perdre_poids",
            token = token,
            isAuthenticated = true,
            updatedAt = System.currentTimeMillis()
        )
        userDao.upsertUser(user)
        sessionPreferences.saveSession(email, token)
        return user
    }

    private fun mapResetError(code: Int, msg: String): Resource.Error {
        val friendly = when {
            code == 404 || msg.contains("invalide", ignoreCase = true) ->
                "Ce lien est invalide ou a déjà été utilisé."
            code == 410 || msg.contains("expiré", ignoreCase = true) ->
                "Ce lien a expiré (15 min). Redemandez un e-mail."
            else -> "Échec : $msg"
        }
        return Resource.Error(friendly)
    }
}
