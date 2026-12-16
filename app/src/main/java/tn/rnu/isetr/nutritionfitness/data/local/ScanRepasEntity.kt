package tn.rnu.isetr.nutritionfitness.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entité Room : historique local des scans IA de repas.
 * imagePath désigne un fichier JPEG stocké dans filesDir/scan_repas/.
 * responseJson conserve la réponse complète (aliments, cuisson, allergènes…)
 * pour réafficher le détail exact du scan.
 */
@Entity(tableName = "scan_repas")
data class ScanRepasEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userEmail: String,
    val imagePath: String,
    val mealName: String,
    val description: String,
    val scanDateIso: String,      // ISO-8601 complet
    val createdAt: Long = System.currentTimeMillis(),
    val kcal: Double,
    val weightG: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val fiberG: Double,
    val responseJson: String
)
