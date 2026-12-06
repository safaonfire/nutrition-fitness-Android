package tn.rnu.isetr.nutritionfitness.data.repository

import tn.rnu.isetr.nutritionfitness.data.NetworkResult
import tn.rnu.isetr.nutritionfitness.data.str
import tn.rnu.isetr.nutritionfitness.data.local.UserDao
import tn.rnu.isetr.nutritionfitness.data.local.UserEntity
import tn.rnu.isetr.nutritionfitness.data.remote.ApiService
import tn.rnu.isetr.nutritionfitness.data.remote.ProfileRequest
import tn.rnu.isetr.nutritionfitness.data.toResult
import tn.rnu.isetr.nutritionfitness.data.toUnitResult

/**
 * Repository responsible for all profile-related operations.
 * Acts as the single source of truth between the remote API and the local Room cache.
 */
class ProfileRepository(
    private val api: ApiService,
    private val userDao: UserDao
) {

    /**
     * GET profile from server and sync into Room.
     * Falls back to the locally cached UserEntity if the server is unreachable.
     */
    suspend fun getProfile(): NetworkResult<UserEntity> {
        return try {
            val response = api.getProfile()
            val result = response.toResult { body ->
                UserEntity(
                    email    = body.str("email"),
                    nom      = body.str("nom"),
                    prenom   = body.str("prenom"),
                    objectif = body.str("objectif"),
                    age      = body.str("age"),
                    poids    = body.str("poids"),
                    taille   = body.str("taille"),
                    sexe     = body.str("sexe"),
                    numTel   = body.str("numTel")
                )
            }
            if (result is NetworkResult.Success) {
                userDao.saveUser(result.data)
            }
            result
        } catch (e: Exception) {
            // Network error: serve stale cache if available
            val cached = userDao.getUserOnce()
            if (cached != null) NetworkResult.Success(cached)
            else NetworkResult.Error("Connexion impossible : ${e.message ?: "serveur injoignable"}.")
        }
    }

    /**
     * PUT updated profile to server and sync the change into Room on success.
     */
    suspend fun updateProfile(
        nom: String, prenom: String, age: Int,
        poids: Double, taille: Double, sexe: String, objectif: String,
        numTel: String = ""
    ): NetworkResult<Unit> {
        return try {
            val request = ProfileRequest(nom, prenom, age, poids, taille, sexe, objectif, numTel)
            val result = api.updateProfile(request).toUnitResult()
            if (result is NetworkResult.Success) {
                // Keep Room in sync with the server
                userDao.updateProfile(nom, prenom, age.toString(), poids.toString(),
                    taille.toString(), sexe, objectif)
            }
            result
        } catch (e: Exception) {
            NetworkResult.Error("Connexion impossible : ${e.message ?: "serveur injoignable"}.")
        }
    }

    /**
     * DELETE own account from server and clear the local session.
     */
    suspend fun deleteAccount(): NetworkResult<Unit> {
        return try {
            val result = api.deleteAccount().toUnitResult()
            if (result is NetworkResult.Success) {
                userDao.clearUser()
            }
            result
        } catch (e: Exception) {
            NetworkResult.Error("Connexion impossible : ${e.message ?: "serveur injoignable"}.")
        }
    }

    /** Read the locally cached profile without hitting the network. */
    suspend fun getCachedProfile(): UserEntity? = userDao.getUserOnce()
}
