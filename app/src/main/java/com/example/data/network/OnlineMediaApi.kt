package com.example.data.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

// ================= OPENVERSE API =================

@JsonClass(generateAdapter = true)
data class OpenverseImageResponse(
    @Json(name = "result_count") val resultCount: Int = 0,
    val results: List<OpenverseImageItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OpenverseImageItem(
    val id: String = "",
    val title: String? = null,
    val creator: String? = null,
    val license: String? = null,
    val url: String? = null,
    val thumbnail: String? = null,
    val filetype: String? = null,
    val width: Int? = null,
    val height: Int? = null
)

@JsonClass(generateAdapter = true)
data class OpenverseAudioResponse(
    @Json(name = "result_count") val resultCount: Int = 0,
    val results: List<OpenverseAudioItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OpenverseAudioItem(
    val id: String = "",
    val title: String? = null,
    val creator: String? = null,
    val license: String? = null,
    val url: String? = null,
    val duration: Int? = null,
    val filetype: String? = null
)

interface OpenverseApiService {
    @GET("v1/images/")
    suspend fun searchImages(
        @Query("q") query: String,
        @Query("license_type") licenseType: String = "commercial",
        @Query("category") category: String? = "illustration",
        @Query("page_size") pageSize: Int = 24
    ): OpenverseImageResponse

    @GET("v1/audio/")
    suspend fun searchAudio(
        @Query("q") query: String,
        @Query("license_type") licenseType: String = "commercial",
        @Query("page_size") pageSize: Int = 24
    ): OpenverseAudioResponse
}

// ================= WIKIMEDIA COMMONS API =================

@JsonClass(generateAdapter = true)
data class WikimediaResponse(
    val query: WikimediaQuery? = null
)

@JsonClass(generateAdapter = true)
data class WikimediaQuery(
    val pages: Map<String, WikimediaPage>? = null
)

@JsonClass(generateAdapter = true)
data class WikimediaPage(
    val pageid: Long = 0L,
    val title: String? = null,
    val imageinfo: List<WikimediaImageInfo>? = null
)

@JsonClass(generateAdapter = true)
data class WikimediaImageInfo(
    val url: String? = null,
    val thumburl: String? = null,
    val mime: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val size: Int? = null,
    val extmetadata: Map<String, WikimediaMetaField>? = null
)

@JsonClass(generateAdapter = true)
data class WikimediaMetaField(
    val value: String? = null
)

interface WikimediaApiService {
    @GET("w/api.php")
    suspend fun searchCommonsFiles(
        @Query("action") action: String = "query",
        @Query("generator") generator: String = "search",
        @Query("gsrnamespace") namespace: Int = 6,
        @Query("gsrsearch") query: String,
        @Query("gsrlimit") limit: Int = 24,
        @Query("prop") prop: String = "imageinfo",
        @Query("iiprop") iiProp: String = "url|mime|size|extmetadata",
        @Query("iiurlwidth") thumbWidth: Int = 900,
        @Query("format") format: String = "json"
    ): WikimediaResponse
}

object NetworkClientFactory {
    val sharedOkHttp: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "VectorStudioAndroid/1.0 (https://vectorstudio.app)")
                    .build()
                chain.proceed(req)
            }
            .addInterceptor(logging)
            .build()
    }

    val openverseApi: OpenverseApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.openverse.org/")
            .client(sharedOkHttp)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(OpenverseApiService::class.java)
    }

    val wikimediaApi: WikimediaApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://commons.wikimedia.org/")
            .client(sharedOkHttp)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(WikimediaApiService::class.java)
    }
}
