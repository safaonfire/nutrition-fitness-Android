package tn.rnu.isetr.nutritionfitness.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WeightLogDao {
    @Query("SELECT * FROM weight_logs WHERE userEmail = :email ORDER BY dateIso DESC, createdAt DESC")
    fun observeLogsForUser(email: String): Flow<List<WeightLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: WeightLogEntity): Long

    @Update
    suspend fun updateLog(log: WeightLogEntity)

    @Delete
    suspend fun deleteLog(log: WeightLogEntity)

    @Query("DELETE FROM weight_logs WHERE userEmail = :email")
    suspend fun deleteAllForUser(email: String)
}
