package tn.rnu.isetr.nutritionfitness.data.repository

import androidx.lifecycle.LiveData
import tn.rnu.isetr.nutritionfitness.data.NetworkResult
import tn.rnu.isetr.nutritionfitness.data.str
import tn.rnu.isetr.nutritionfitness.data.local.UserDao
import tn.rnu.isetr.nutritionfitness.data.local.UserEntity
import tn.rnu.isetr.nutritionfitness.data.remote.ApiService
import tn.rnu.isetr.nutritionfitness.data.remote.ForgotPasswordRequest
import tn.rnu.isetr.nutritionfitness.data.remote.LoginRequest
import tn.rnu.isetr.nutritionfitness.data.remote.RegisterRequest
import tn.rnu.isetr.nutritionfitness.data.remote.ResetPasswordRequest
import tn.rnu.isetr.nutritionfitness.data.toResult
import tn.rnu.isetr.nutritionfitness.data.toUnitResult

class AuthRepository(
    private val api: ApiService,
    private val userDao: UserDao
) {

    /** LiveData that drives the login/logout routing in MainActivity. */
    val authenticatedUser: LiveData<UserEntity?> = userDao.getUser()

    /** Quick synchronous check used only at cold start. */
    suspend fun hasActiveSession(): Boolean = userDao.getUserOnce() != null

    /**
     * Login: calls the API, persists the returned user in Room.
     * Returns NetworkResult.Success(UserEntity) or NetworkResult.Error.
     */
    suspend fun login(email: String, password: String): NetworkResult<UserEntity> {
        return try {
            val response = api.login(LoginRequest(email, password))
            val result = response.toResult { body ->
                UserEntity(
                    email   = body.str("email").ifBlank { email },
                    nom     = body.str("nom"),
                    prenom  = body.str("prenom"),
                    objectif= body.str("objectif"),
                    age     = body.str("age"),
                    poids   = body.str("poids"),
                    taille  = body.str("taille"),
                    sexe    = body.str("sexe")
                )
            }
            if (result is NetworkResult.Success) {
                userDao.saveUser(result.data)
            }
            result
        } catch (e: Exception) {
            NetworkResult.Error("Connexion impossible : ${e.message ?: "serveur injoignable"}.")
        }
    }

    /**
     * Register: calls the API. On success the user is NOT auto-logged in;
     * they are directed to the login screen.
     */
    suspend fun register(request: RegisterRequest): NetworkResult<Unit> {
        return try {
            api.register(request).toUnitResult()
        } catch (e: Exception) {
            NetworkResult.Error("Connexion impossible : ${e.message ?: "serveur injoignable"}.")
        }
    }

    /**
     * Logout: calls the API, clears the Room session regardless of server response.
     */
    suspend fun logout(): NetworkResult<Unit> {
        return try {
            val result = api.logout().toUnitResult()
            userDao.clearUser() // always clear locally
            result
        } catch (e: Exception) {
            userDao.clearUser()
            NetworkResult.Error("Déconnexion locale effectuée (serveur injoignable).")
        }
    }

    suspend fun forgotPassword(email: String): NetworkResult<Unit> {
        return try {
            api.forgotPassword(ForgotPasswordRequest(email)).toUnitResult()
        } catch (e: Exception) {
            NetworkResult.Error("Connexion impossible : ${e.message ?: "serveur injoignable"}.")
        }
    }

    suspend fun resetPassword(token: String, newPassword: String): NetworkResult<Unit> {
        return try {
            api.resetPassword(ResetPasswordRequest(token, newPassword)).toUnitResult()
        } catch (e: Exception) {
            NetworkResult.Error("Connexion impossible : ${e.message ?: "serveur injoignable"}.")
        }
    }
}
