package com.example.data.local

import android.content.Context
import android.net.Uri
import com.example.model.StudioProject
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class ProjectRepository(
    private val projectDao: ProjectDao,
    private val calibrationDao: CharacterCalibrationDao
) {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val projectAdapter = moshi.adapter(StudioProject::class.java)

    val projectsFlow: Flow<List<StudioProject>> = projectDao.observeAllProjects().map { entities ->
        entities.mapNotNull { entity ->
            runCatching { projectAdapter.fromJson(entity.projectJson) }.getOrNull()
        }
    }

    val calibrationsFlow: Flow<List<CharacterCalibrationEntity>> =
        calibrationDao.observeAllCalibrations()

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

    suspend fun getCalibration(characterKey: String): CharacterCalibrationEntity? =
        calibrationDao.getCalibration(characterKey)

    suspend fun saveCalibration(entity: CharacterCalibrationEntity) {
        calibrationDao.upsertCalibration(entity)
    }

    suspend fun deleteCalibration(characterKey: String) {
        calibrationDao.deleteCalibration(characterKey)
    }

    suspend fun copyLocalUriToFiles(
        context: Context,
        uri: Uri,
        prefix: String,
        fallbackExt: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val ext = when {
                mime.contains("png") -> "png"
                mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
                mime.contains("mp4") -> "mp4"
                mime.contains("webm") -> "webm"
                mime.contains("wav") -> "wav"
                mime.contains("mpeg") -> "mp3"
                mime.contains("mp4a") || mime.contains("m4a") -> "m4a"
                else -> fallbackExt
            }
            val dir = File(context.filesDir, "studio_local_media").apply { mkdirs() }
            val outFile = File(dir, "${prefix}_${UUID.randomUUID().toString().take(8)}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException("Unable to read selected file")
            outFile.absolutePath
        }
    }
}
