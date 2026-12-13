package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "studio_projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val aspectRatio: String,
    val durationSec: Float,
    val projectJson: String,
    val updatedAtMs: Long
)

@Entity(tableName = "cached_assets")
data class CachedAssetEntity(
    @PrimaryKey val id: String,
    val title: String,
    val sourceProvider: String,
    val license: String,
    val localFilePath: String,
    val isAudio: Boolean,
    val durationSec: Float,
    val downloadedAtMs: Long
)

@Entity(tableName = "character_calibrations")
data class CharacterCalibrationEntity(
    @PrimaryKey val characterKey: String,
    val rigMode: String,
    val mouthBoxX: Float,
    val mouthBoxY: Float,
    val mouthBoxW: Float,
    val mouthBoxH: Float,
    val eyesBoxX: Float,
    val eyesBoxY: Float,
    val eyesBoxW: Float,
    val eyesBoxH: Float,
    val eyebrowsBoxX: Float,
    val eyebrowsBoxY: Float,
    val eyebrowsBoxW: Float,
    val eyebrowsBoxH: Float,
    val mouthOffsetX: Float,
    val mouthOffsetY: Float,
    val mouthWidthScale: Float,
    val mouthHeightScale: Float,
    val updatedAtMs: Long
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM studio_projects ORDER BY updatedAtMs DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM studio_projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(entity: ProjectEntity)

    @Query("DELETE FROM studio_projects WHERE id = :id")
    suspend fun deleteProject(id: String)
}

@Dao
interface CachedAssetDao {
    @Query("SELECT * FROM cached_assets ORDER BY downloadedAtMs DESC")
    fun observeAllAssets(): Flow<List<CachedAssetEntity>>

    @Query("SELECT * FROM cached_assets WHERE isAudio = :isAudio ORDER BY downloadedAtMs DESC")
    fun observeAssetsByType(isAudio: Boolean): Flow<List<CachedAssetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAsset(entity: CachedAssetEntity)

    @Query("DELETE FROM cached_assets WHERE id = :id")
    suspend fun deleteAsset(id: String)
}

@Dao
interface CharacterCalibrationDao {
    @Query("SELECT * FROM character_calibrations WHERE characterKey = :key LIMIT 1")
    suspend fun getCalibration(key: String): CharacterCalibrationEntity?

    @Query("SELECT * FROM character_calibrations ORDER BY updatedAtMs DESC")
    fun observeAllCalibrations(): Flow<List<CharacterCalibrationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCalibration(entity: CharacterCalibrationEntity)

    @Query("DELETE FROM character_calibrations WHERE characterKey = :key")
    suspend fun deleteCalibration(key: String)
}

@Database(
    entities = [ProjectEntity::class, CachedAssetEntity::class, CharacterCalibrationEntity::class],
    version = 2,
    exportSchema = false
)
abstract class StudioDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun cachedAssetDao(): CachedAssetDao
    abstract fun characterCalibrationDao(): CharacterCalibrationDao

    companion object {
        @Volatile
        private var INSTANCE: StudioDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS character_calibrations (
                        characterKey TEXT NOT NULL PRIMARY KEY,
                        rigMode TEXT NOT NULL,
                        mouthBoxX REAL NOT NULL,
                        mouthBoxY REAL NOT NULL,
                        mouthBoxW REAL NOT NULL,
                        mouthBoxH REAL NOT NULL,
                        eyesBoxX REAL NOT NULL,
                        eyesBoxY REAL NOT NULL,
                        eyesBoxW REAL NOT NULL,
                        eyesBoxH REAL NOT NULL,
                        eyebrowsBoxX REAL NOT NULL,
                        eyebrowsBoxY REAL NOT NULL,
                        eyebrowsBoxW REAL NOT NULL,
                        eyebrowsBoxH REAL NOT NULL,
                        mouthOffsetX REAL NOT NULL,
                        mouthOffsetY REAL NOT NULL,
                        mouthWidthScale REAL NOT NULL,
                        mouthHeightScale REAL NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): StudioDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudioDatabase::class.java,
                    "vector_studio_db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
