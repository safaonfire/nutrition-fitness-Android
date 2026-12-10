package tn.rnu.isetr.nutritionfitness.data.repository

import kotlinx.coroutines.flow.Flow
import tn.rnu.isetr.nutritionfitness.data.local.UserDao
import tn.rnu.isetr.nutritionfitness.data.local.UserEntity
import tn.rnu.isetr.nutritionfitness.data.remote.ApiService
import tn.rnu.isetr.nutritionfitness.data.remote.ProfileRequest
import tn.rnu.isetr.nutritionfitness.data.remote.RetrofitClient
import tn.rnu.isetr.nutritionfitness.model.Resource

/**
 * Repository métier chargé du profil utilisateur (synchronisation API Retrofit <-> cache Room).
 */
class ProfileRepository(
    private val api: ApiService,
    private val userDao: UserDao
) {

    val profileFlow: Flow<UserEntity?> = userDao.observeAuthenticatedUser()

    suspend fun getCurrentCachedProfile(): UserEntity? = userDao.getCurrentUser()

    suspend fun refreshProfile(): Resource<UserEntity> {
        return try {
            val response = api.getProfile()
            if (response.isSuccessful) {
                val body = response.body()
                val existing = userDao.getCurrentUser()
                if (body == null) {
                    return existing?.let { Resource.Success(it) }
                        ?: Resource.Error("Profil introuvable sur le serveur.")
                }
                val updated = UserEntity(
                    id = 1,
                    email = body.email?.takeIf { it.isNotBlank() } ?: existing?.email.orEmpty(),
                    nom = body.nom?.takeIf { it.isNotBlank() } ?: existing?.nom.orEmpty(),
                    prenom = body.prenom?.takeIf { it.isNotBlank() } ?: existing?.prenom.orEmpty(),
                    numTel = body.numTel?.takeIf { it.isNotBlank() } ?: existing?.numTel.orEmpty(),
                    dateNaissance = body.dateNaissance?.takeIf { it.isNotBlank() }
                        ?: existing?.dateNaissance.orEmpty(),
                    poids = body.poids ?: existing?.poids ?: 0.0,
                    taille = body.taille ?: existing?.taille ?: 0.0,
                    sexe = body.sexe?.takeIf { it.isNotBlank() } ?: existing?.sexe?.ifBlank { "HOMME" } ?: "HOMME",
                    objectif = body.objectif?.takeIf { it.isNotBlank() }
                        ?: existing?.objectif?.ifBlank { "perdre_poids" }
                        ?: "perdre_poids",
                    token = existing?.token?.ifBlank { RetrofitClient.COOKIE_SESSION_MARKER }
                        ?: RetrofitClient.COOKIE_SESSION_MARKER,
                    isAuthenticated = true,
                    updatedAt = System.currentTimeMillis()
                )
                userDao.upsertUser(updated)
                Resource.Success(updated)
            } else {
                NetworkErrorParser.toHttpError(response)
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    suspend fun updateProfile(request: ProfileRequest): Resource<UserEntity> {
        return try {
            val response = api.updateProfile(request)
            if (response.isSuccessful) {
                val existing = userDao.getCurrentUser()
                val body = response.body()
                val updated = UserEntity(
                    id = 1,
                    email = body?.email?.takeIf { it.isNotBlank() } ?: existing?.email.orEmpty(),
                    nom = body?.nom?.takeIf { it.isNotBlank() } ?: request.nom,
                    prenom = body?.prenom?.takeIf { it.isNotBlank() } ?: request.prenom,
                    numTel = body?.numTel?.takeIf { it.isNotBlank() }
                        ?: request.numTel.ifBlank { existing?.numTel.orEmpty() },
                    dateNaissance = body?.dateNaissance?.takeIf { it.isNotBlank() }
                        ?: request.dateNaissance,
                    poids = body?.poids ?: request.poids,
                    taille = body?.taille ?: request.taille,
                    sexe = body?.sexe?.takeIf { it.isNotBlank() } ?: request.sexe,
                    objectif = body?.objectif?.takeIf { it.isNotBlank() } ?: request.objectif,
                    token = existing?.token?.ifBlank { RetrofitClient.COOKIE_SESSION_MARKER }
                        ?: RetrofitClient.COOKIE_SESSION_MARKER,
                    isAuthenticated = true,
                    updatedAt = System.currentTimeMillis()
                )
                userDao.upsertUser(updated)
                Resource.Success(updated)
            } else {
                val err = NetworkErrorParser.toHttpError(response)
                val friendly = if (err.message.contains("Objectif invalide", ignoreCase = true)) {
                    "Enregistrement impossible : incompatibilité des objectifs dans le backend."
                } else {
                    err.message
                }
                Resource.Error(friendly, isUnauthorized = err.isUnauthorized)
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }
}
