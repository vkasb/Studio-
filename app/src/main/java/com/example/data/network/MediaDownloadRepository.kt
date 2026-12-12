package com.example.data.network

import android.content.Context
import android.net.Uri
import com.example.data.local.CachedAssetEntity
import com.example.data.local.ProjectRepository
import com.example.model.OnlineMediaResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class MediaDownloadRepository(
    private val context: Context,
    private val projectRepository: ProjectRepository
) {
    private val mediaCacheDir: File by lazy {
        File(context.filesDir, "media_cache").apply { mkdirs() }
    }

    suspend fun searchImages(
        query: String,
        includeIllustrationsOnly: Boolean
    ): Result<List<OnlineMediaResult>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanQuery = query.trim().ifBlank { "cartoon nature tree" }
            coroutineScope {
                val openverseDeferred = async {
                    runCatching {
                        val cat = if (includeIllustrationsOnly) "illustration" else null
                        NetworkClientFactory.openverseApi.searchImages(
                            query = cleanQuery,
                            licenseType = "commercial",
                            category = cat
                        ).results.mapNotNull { item ->
                            val dl = item.url ?: item.thumbnail ?: return@mapNotNull null
                            OnlineMediaResult(
                                id = "ov_img_${item.id}",
                                title = item.title?.takeIf { it.isNotBlank() } ?: "Openverse Vector",
                                creator = item.creator?.takeIf { it.isNotBlank() } ?: "Community Artist",
                                license = (item.license ?: "CC0 / CC-BY").uppercase(),
                                sourceProvider = "Openverse",
                                previewUrl = item.thumbnail ?: dl,
                                downloadUrl = dl,
                                isAudio = false
                            )
                        }
                    }.getOrDefault(emptyList())
                }

                val wikimediaDeferred = async {
                    runCatching {
                        val suffix = if (includeIllustrationsOnly) " filetype:bitmap|drawing" else ""
                        NetworkClientFactory.wikimediaApi.searchCommonsFiles(
                            query = "$cleanQuery$suffix"
                        ).query?.pages?.values?.mapNotNull { page ->
                            val info = page.imageinfo?.firstOrNull() ?: return@mapNotNull null
                            val mime = info.mime.orEmpty()
                            if (!mime.startsWith("image/")) return@mapNotNull null
                            // Use thumburl for SVGs so Android BitmapFactory decodes crisp PNG raster!
                            val bestUrl = if (mime.contains("svg")) info.thumburl ?: info.url else info.thumburl ?: info.url
                            val dl = bestUrl ?: return@mapNotNull null
                            val license = info.extmetadata?.get("LicenseShortName")?.value
                                ?: "Wikimedia Commons"
                            val artist = info.extmetadata?.get("Artist")?.value
                                ?.replace(Regex("<[^>]*>"), "")
                                ?.trim()
                                ?.take(40)
                                ?: "Wikimedia Contributor"
                            OnlineMediaResult(
                                id = "wm_${page.pageid}",
                                title = page.title?.removePrefix("File:")?.substringBeforeLast('.') ?: "Commons Asset",
                                creator = artist.ifBlank { "Wikimedia Contributor" },
                                license = license,
                                sourceProvider = "Wikimedia",
                                previewUrl = info.thumburl ?: dl,
                                downloadUrl = dl,
                                isAudio = false
                            )
                        }.orEmpty()
                    }.getOrDefault(emptyList())
                }

                val merged = openverseDeferred.await() + wikimediaDeferred.await()
                if (merged.isEmpty()) {
                    throw IllegalStateException("No online copyright-free images found for \"$cleanQuery\".")
                }
                merged
            }
        }
    }

    suspend fun searchAudio(query: String): Result<List<OnlineMediaResult>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanQuery = query.trim().ifBlank { "cinematic ambient" }
            val response = NetworkClientFactory.openverseApi.searchAudio(
                query = cleanQuery,
                licenseType = "commercial"
            )
            response.results.mapNotNull { item ->
                val audioUrl = item.url ?: return@mapNotNull null
                OnlineMediaResult(
                    id = "ov_aud_${item.id}",
                    title = item.title?.takeIf { it.isNotBlank() } ?: "Copyright-Free Track",
                    creator = item.creator?.takeIf { it.isNotBlank() } ?: "Openverse Musician",
                    license = (item.license ?: "CC-BY").uppercase(),
                    sourceProvider = "Openverse Audio",
                    previewUrl = audioUrl,
                    downloadUrl = audioUrl,
                    isAudio = true,
                    durationSec = ((item.duration ?: 15000) / 1000f).coerceAtLeast(1f)
                )
            }
        }
    }

    suspend fun downloadAndCache(item: OnlineMediaResult): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val safeExt = if (item.isAudio) {
                when {
                    item.downloadUrl.contains(".wav", ignoreCase = true) -> "wav"
                    item.downloadUrl.contains(".ogg", ignoreCase = true) -> "ogg"
                    else -> "mp3"
                }
            } else {
                when {
                    item.downloadUrl.contains(".png", ignoreCase = true) -> "png"
                    item.downloadUrl.contains(".webp", ignoreCase = true) -> "webp"
                    else -> "jpg"
                }
            }
            val safeId = item.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val targetFile = File(mediaCacheDir, "$safeId.$safeExt")

            if (!targetFile.exists() || targetFile.length() == 0L) {
                val request = Request.Builder().url(item.downloadUrl).build()
                NetworkClientFactory.sharedOkHttp.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Download failed with HTTP ${resp.code}")
                    }
                    val body = resp.body ?: throw IllegalStateException("Empty response body")
                    FileOutputStream(targetFile).use { out ->
                        body.byteStream().copyTo(out)
                    }
                }
            }

            projectRepository.recordCachedAsset(
                CachedAssetEntity(
                    id = item.id,
                    title = item.title,
                    sourceProvider = item.sourceProvider,
                    license = item.license,
                    localFilePath = targetFile.absolutePath,
                    isAudio = item.isAudio,
                    durationSec = item.durationSec,
                    downloadedAtMs = System.currentTimeMillis()
                )
            )
            targetFile.absolutePath
        }
    }

    suspend fun copyLocalUriToFiles(uri: Uri, prefix: String, ext: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val target = File(mediaCacheDir, "${prefix}_${UUID.randomUUID().toString().take(8)}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException("Cannot read selected file")
            target.absolutePath
        }
    }
}
