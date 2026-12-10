package tn.rnu.isetr.nutritionfitness.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entité Room pour le suivi historique du poids et des mesures (journal métier local).
 */
@Entity(tableName = "weight_logs")
data class WeightLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userEmail: String,
    val weightKg: Double,
    val dateIso: String,     // "YYYY-MM-DD"
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
