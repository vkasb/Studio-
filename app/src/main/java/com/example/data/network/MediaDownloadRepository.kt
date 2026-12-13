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
        includeIllustrationsOnly: Boolean,
        categoryFilter: com.example.model.OnlineAssetCategory = com.example.model.OnlineAssetCategory.ALL
    ): Result<List<OnlineMediaResult>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanQuery = query.trim().ifBlank { categoryFilter.defaultQuery }
            val queryWithCategory = when (categoryFilter) {
                com.example.model.OnlineAssetCategory.CHARACTERS ->
                    if (cleanQuery.contains("character", true)) cleanQuery else "$cleanQuery cartoon character"
                com.example.model.OnlineAssetCategory.VEHICLES ->
                    if (cleanQuery.contains("car", true) || cleanQuery.contains("vehicle", true)) cleanQuery else "$cleanQuery vehicle"
                com.example.model.OnlineAssetCategory.OBJECTS ->
                    if (cleanQuery.contains("object", true) || cleanQuery.contains("prop", true)) cleanQuery else "$cleanQuery object"
                com.example.model.OnlineAssetCategory.BACKGROUNDS ->
                    if (cleanQuery.contains("background", true) || cleanQuery.contains("scene", true)) cleanQuery else "$cleanQuery landscape"
                com.example.model.OnlineAssetCategory.ALL -> cleanQuery
            }
            val preferIllustrations = includeIllustrationsOnly && categoryFilter != com.example.model.OnlineAssetCategory.BACKGROUNDS

            coroutineScope {
                val openverseDeferred = async {
                    runCatching {
                        val cat = if (preferIllustrations) "illustration" else null
                        NetworkClientFactory.openverseApi.searchImages(
                            query = queryWithCategory,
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
                                isAudio = false,
                                widthPx = item.width ?: 0,
                                heightPx = item.height ?: 0,
                                assetCategory = categoryFilter,
                                mimeType = item.filetype?.let { "image/$it" } ?: "image/png"
                            )
                        }
                    }.getOrDefault(emptyList())
                }

                val wikimediaDeferred = async {
                    runCatching {
                        val suffix = if (preferIllustrations) " filetype:bitmap|drawing" else ""
                        NetworkClientFactory.wikimediaApi.searchCommonsFiles(
                            query = "$queryWithCategory$suffix"
                        ).query?.pages?.values?.mapNotNull { page ->
                            val info = page.imageinfo?.firstOrNull() ?: return@mapNotNull null
                            val mime = info.mime.orEmpty()
                            if (!mime.startsWith("image/")) return@mapNotNull null
                            val dl = selectBestOriginalImageUrl(mime, info.url, info.thumburl) ?: return@mapNotNull null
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
                                isAudio = false,
                                widthPx = info.width ?: 0,
                                heightPx = info.height ?: 0,
                                assetCategory = categoryFilter,
                                mimeType = mime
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

    suspend fun downloadAndCache(
        item: OnlineMediaResult,
        onProgress: (Float) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val safeExt = if (item.isAudio) {
                when {
                    item.downloadUrl.contains(".wav", ignoreCase = true) -> "wav"
                    item.downloadUrl.contains(".ogg", ignoreCase = true) -> "ogg"
                    else -> "mp3"
                }
            } else {
                when {
                    item.downloadUrl.contains(".png", ignoreCase = true) || item.mimeType.contains("png", true) || item.mimeType.contains("svg", true) -> "png"
                    item.downloadUrl.contains(".webp", ignoreCase = true) -> "webp"
                    else -> "jpg"
                }
            }
            val safeId = item.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val targetFile = File(mediaCacheDir, "$safeId.$safeExt")

            if (!targetFile.exists() || targetFile.length() == 0L) {
                onProgress(0.05f)
                val request = Request.Builder().url(item.downloadUrl).build()
                NetworkClientFactory.sharedOkHttp.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Download failed with HTTP ${resp.code}")
                    }
                    val body = resp.body ?: throw IllegalStateException("Empty response body")
                    val totalBytes = body.contentLength()
                    var downloaded = 0L
                    val buf = ByteArray(16 * 1024)
                    body.byteStream().use { input ->
                        FileOutputStream(targetFile).use { out ->
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                out.write(buf, 0, read)
                                downloaded += read
                                if (totalBytes > 0L) {
                                    onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0.05f, 0.98f))
                                } else {
                                    onProgress(((downloaded % 500_000L) / 500_000f * 0.8f + 0.1f).coerceIn(0.1f, 0.9f))
                                }
                            }
                        }
                    }
                }
            }
            onProgress(1.0f)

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

    companion object {
        /**
         * Ensures full-resolution ORIGINAL URL is selected for raster PNG/JPG/WebP assets
         * (preserving transparency and pixel crispness) rather than downscaled thumbnails.
         * For vector SVGs (which Android BitmapFactory can't decode natively), promotes the raster URL to 2048px PNG.
         */
        fun selectBestOriginalImageUrl(mime: String, originalUrl: String?, thumbUrl: String?): String? {
            return if (mime.contains("svg", ignoreCase = true)) {
                val highResThumb = thumbUrl?.replace(Regex("/(\\d+)px-"), "/2048px-")
                highResThumb ?: originalUrl
            } else {
                originalUrl?.takeIf { it.isNotBlank() } ?: thumbUrl
            }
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
