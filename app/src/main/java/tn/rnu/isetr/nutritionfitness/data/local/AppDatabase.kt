package tn.rnu.isetr.nutritionfitness.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [UserEntity::class, WeightLogEntity::class, ScanRepasEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun weightLogDao(): WeightLogDao
    abstract fun scanRepasDao(): ScanRepasDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /** Migration 1 -> 2 : table de l'historique des scans de repas. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `scan_repas` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`userEmail` TEXT NOT NULL, " +
                            "`imagePath` TEXT NOT NULL, " +
                            "`mealName` TEXT NOT NULL, " +
                            "`description` TEXT NOT NULL, " +
                            "`scanDateIso` TEXT NOT NULL, " +
                            "`createdAt` INTEGER NOT NULL, " +
                            "`kcal` REAL NOT NULL, " +
                            "`weightG` REAL NOT NULL, " +
                            "`proteinG` REAL NOT NULL, " +
                            "`carbsG` REAL NOT NULL, " +
                            "`fatG` REAL NOT NULL, " +
                            "`fiberG` REAL NOT NULL, " +
                            "`responseJson` TEXT NOT NULL)"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "nutrifit_database"
                ).addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
