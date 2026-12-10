package tn.rnu.isetr.nutritionfitness.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entité Room représentant l'utilisateur connecté, ses données de profil et son jeton/statut de session.
 */
@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: Int = 1,
    val email: String = "",
    val nom: String = "",
    val prenom: String = "",
    val numTel: String = "",
    val dateNaissance: String = "",   // "YYYY-MM-DD"
    val poids: Double = 0.0,
    val taille: Double = 0.0,
    val sexe: String = "HOMME",
    val objectif: String = "perdre_poids",
    val token: String = "",
    val isAuthenticated: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)
