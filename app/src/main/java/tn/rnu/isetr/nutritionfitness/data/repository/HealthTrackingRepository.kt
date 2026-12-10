package tn.rnu.isetr.nutritionfitness.data.repository

import kotlinx.coroutines.flow.Flow
import tn.rnu.isetr.nutritionfitness.data.local.WeightLogDao
import tn.rnu.isetr.nutritionfitness.data.local.WeightLogEntity
import tn.rnu.isetr.nutritionfitness.model.Resource

/**
 * Repository métier chargé du journal de suivi de poids et des mesures locales dans Room.
 */
class HealthTrackingRepository(
    private val weightLogDao: WeightLogDao
) {

    fun observeWeightLogs(email: String): Flow<List<WeightLogEntity>> =
        weightLogDao.observeLogsForUser(email)

    suspend fun addWeightLog(
        email: String,
        weightKg: Double,
        dateIso: String,
        note: String
    ): Resource<Unit> {
        return try {
            weightLogDao.insertLog(
                WeightLogEntity(
                    userEmail = email,
                    weightKg = weightKg,
                    dateIso = dateIso,
                    note = note.trim()
                )
            )
            Resource.Success(Unit, message = "Mesure ajoutée.")
        } catch (e: Exception) {
            Resource.Error("Impossible d'enregistrer la mesure : ${e.message ?: "erreur locale"}")
        }
    }

    suspend fun updateWeightLog(log: WeightLogEntity): Resource<Unit> {
        return try {
            weightLogDao.updateLog(log)
            Resource.Success(Unit, message = "Mesure mise à jour.")
        } catch (e: Exception) {
            Resource.Error("Impossible de modifier la mesure : ${e.message ?: "erreur locale"}")
        }
    }

    suspend fun deleteWeightLog(log: WeightLogEntity): Resource<Unit> {
        return try {
            weightLogDao.deleteLog(log)
            Resource.Success(Unit, message = "Mesure supprimée.")
        } catch (e: Exception) {
            Resource.Error("Impossible de supprimer la mesure : ${e.message ?: "erreur locale"}")
        }
    }

    suspend fun clearLogsForUser(email: String) {
        if (email.isNotBlank()) {
            weightLogDao.deleteAllForUser(email)
        }
    }
}
