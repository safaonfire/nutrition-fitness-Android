package tn.rnu.isetr.nutritionfitness.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity that persists the authenticated user's session.
 * A single row (id = 1) is kept; absence of a row means no active session.
 */
@Entity(tableName = "user_session")
data class UserEntity(
    @PrimaryKey val id: Int = 1,  // Always 1 — only one session at a time
    val email: String,
    val nom: String,
    val prenom: String,
    val objectif: String,
    val age: String,
    val poids: String,
    val taille: String,
    val sexe: String,
    val numTel: String = ""
)
