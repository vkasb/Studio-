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

@Database(
    entities = [ProjectEntity::class, CachedAssetEntity::class],
    version = 1,
    exportSchema = false
)
abstract class StudioDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun cachedAssetDao(): CachedAssetDao

    companion object {
        @Volatile
        private var INSTANCE: StudioDatabase? = null

        fun getInstance(context: Context): StudioDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudioDatabase::class.java,
                    "vector_studio_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
