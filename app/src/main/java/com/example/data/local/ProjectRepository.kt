package com.example.data.local

import com.example.model.StudioProject
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ProjectRepository(
    private val projectDao: ProjectDao,
    private val cachedAssetDao: CachedAssetDao
) {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val projectAdapter = moshi.adapter(StudioProject::class.java)

    val projectsFlow: Flow<List<StudioProject>> = projectDao.observeAllProjects().map { entities ->
        entities.mapNotNull { entity ->
            runCatching { projectAdapter.fromJson(entity.projectJson) }.getOrNull()
        }
    }

    val cachedAssetsFlow: Flow<List<CachedAssetEntity>> = cachedAssetDao.observeAllAssets()

    suspend fun saveProject(project: StudioProject) {
        val updated = project.copy(updatedAtMs = System.currentTimeMillis())
        val json = projectAdapter.toJson(updated)
        projectDao.upsertProject(
            ProjectEntity(
                id = updated.id,
                title = updated.title,
                aspectRatio = updated.aspectRatio.name,
                durationSec = updated.durationSec,
                projectJson = json,
                updatedAtMs = updated.updatedAtMs
            )
        )
    }

    suspend fun loadProject(id: String): StudioProject? {
        val entity = projectDao.getProjectById(id) ?: return null
        return runCatching { projectAdapter.fromJson(entity.projectJson) }.getOrNull()
    }

    suspend fun deleteProject(id: String) {
        projectDao.deleteProject(id)
    }

    suspend fun recordCachedAsset(asset: CachedAssetEntity) {
        cachedAssetDao.upsertAsset(asset)
    }

    suspend fun deleteCachedAsset(id: String) {
        cachedAssetDao.deleteAsset(id)
    }
}
