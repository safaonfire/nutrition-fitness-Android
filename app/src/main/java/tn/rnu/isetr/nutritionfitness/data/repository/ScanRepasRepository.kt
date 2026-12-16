package tn.rnu.isetr.nutritionfitness.data.repository

import android.content.Context
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import tn.rnu.isetr.nutritionfitness.data.local.ScanRepasDao
import tn.rnu.isetr.nutritionfitness.data.local.ScanRepasEntity
import tn.rnu.isetr.nutritionfitness.data.remote.FoodAnalysisResponse
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Historique local des scans IA de repas.
 * - L'image compressée (celle envoyée au backend) est copiée dans filesDir/scan_repas/.
 * - La réponse JSON complète est conservée dans Room pour réafficher le détail.
 */
@kotlinx.coroutines.ExperimentalCoroutinesApi
class ScanRepasRepository(
    private val appContext: Context,
    private val scanRepasDao: ScanRepasDao,
    private val profileRepository: ProfileRepository
) {

    private val gson = Gson()

    /** Flux réactif de l'historique du client connecté. */
    val scansFlow: Flow<List<ScanRepasEntity>> =
        profileRepository.profileFlow.flatMapLatest { user ->
            val email = user?.email.orEmpty()
            if (email.isBlank()) flowOf(emptyList())
            else scanRepasDao.observeScansForUser(email)
        }

    /**
     * Enregistre un scan réussi : image + réponse IA complète.
     * Retourne l'identifiant inséré, ou null en cas d'échec silencieux.
     */
    suspend fun sauvegarderScan(
        imageBytes: ByteArray,
        response: FoodAnalysisResponse
    ): Long? = withContext(Dispatchers.IO) {
        try {
            val email = profileRepository.getCurrentCachedProfile()?.email.orEmpty()
            if (email.isBlank()) return@withContext null

            // Copie de l'image analysée
            val dossier = File(appContext.filesDir, "scan_repas").apply { mkdirs() }
            val horodatage = System.currentTimeMillis()
            val fichier = File(dossier, "scan_$horodatage.jpg")
            fichier.writeBytes(imageBytes)

            val t = response.total_nutrition
            val scan = ScanRepasEntity(
                userEmail = email,
                imagePath = fichier.name,
                mealName = response.meal_name?.takeIf { it.isNotBlank() } ?: "Repas scanné",
                description = response.description.orEmpty(),
                scanDateIso = LocalDateTime.now()
                    .format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                createdAt = horodatage,
                kcal = t?.calories ?: 0.0,
                weightG = response.total_weight_g ?: 0.0,
                proteinG = t?.protein_g ?: 0.0,
                carbsG = t?.carbs_g ?: 0.0,
                fatG = t?.fat_g ?: 0.0,
                fiberG = t?.fiber_g ?: 0.0,
                responseJson = gson.toJson(response)
            )
            scanRepasDao.insertScan(scan)
        } catch (e: Exception) {
            null
        }
    }

    /** Détail complet (réponse IA) d'un scan. */
    fun parserDetail(scan: ScanRepasEntity): FoodAnalysisResponse? {
        return try {
            gson.fromJson(scan.responseJson, FoodAnalysisResponse::class.java)
        } catch (e: Exception) {
            null
        }
    }

    /** Fichier image d'un scan (null si absent). */
    fun fichierImage(scan: ScanRepasEntity): File? {
        val fichier = File(File(appContext.filesDir, "scan_repas"), scan.imagePath)
        return if (fichier.isFile) fichier else null
    }

    suspend fun supprimerScan(scan: ScanRepasEntity) = withContext(Dispatchers.IO) {
        fichierImage(scan)?.delete()
        scanRepasDao.deleteById(scan.id)
    }
}
