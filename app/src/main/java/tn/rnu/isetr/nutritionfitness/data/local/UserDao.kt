package tn.rnu.isetr.nutritionfitness.data.local

import androidx.lifecycle.LiveData
import androidx.room.*

@Dao
interface UserDao {

    /** Insert or replace the session user. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveUser(user: UserEntity)

    /** Returns the active session, observed as LiveData. Null means logged out. */
    @Query("SELECT * FROM user_session WHERE id = 1 LIMIT 1")
    fun getUser(): LiveData<UserEntity?>

    /** Synchronous read used at app start to decide the launch destination. */
    @Query("SELECT * FROM user_session WHERE id = 1 LIMIT 1")
    suspend fun getUserOnce(): UserEntity?

    /** Delete the session on logout. */
    @Query("DELETE FROM user_session")
    suspend fun clearUser()

    /** Update profile fields locally after a successful PUT. */
    @Query("""
        UPDATE user_session
        SET nom=:nom, prenom=:prenom, age=:age, poids=:poids, taille=:taille, sexe=:sexe, objectif=:objectif
        WHERE id = 1
    """)
    suspend fun updateProfile(
        nom: String, prenom: String, age: String,
        poids: String, taille: String, sexe: String, objectif: String
    )
}
