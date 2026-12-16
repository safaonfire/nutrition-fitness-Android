package tn.rnu.isetr.nutritionfitness.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanRepasDao {

    @Query("SELECT * FROM scan_repas WHERE userEmail = :email ORDER BY createdAt DESC")
    fun observeScansForUser(email: String): Flow<List<ScanRepasEntity>>

    @Query("SELECT * FROM scan_repas WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): ScanRepasEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScan(scan: ScanRepasEntity): Long

    @Query("DELETE FROM scan_repas WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM scan_repas WHERE userEmail = :email")
    suspend fun deleteAllForUser(email: String)
}
