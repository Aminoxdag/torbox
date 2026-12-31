package com.torbox.manager.data.api

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Query

/**
 * Official TorBox API (https://api-docs.torbox.app, OpenAPI at https://api.torbox.app/openapi.json).
 * Auth: Authorization: Bearer <API key> — added by an interceptor, never logged.
 */
interface TorboxApi {

    @GET("v1/api/user/me")
    suspend fun me(): Response<ApiResponse<UserData>>

    @GET("v1/api/user/stats")
    suspend fun stats(
        @Query("general") general: Boolean = true,
        @Query("bandwidth") bandwidth: Boolean = true,
        @Query("bandwidth_grouping") grouping: String = "day"
    ): Response<ApiResponse<UserStats>>

    @GET("v1/api/torrents/mylist")
    suspend fun torrents(
        @Query("bypass_cache") bypassCache: Boolean = true,
        @Query("limit") limit: Int = 1000,
        @Query("files") files: Boolean = true
    ): Response<ApiResponse<List<RemoteItem>>>

    @GET("v1/api/webdl/mylist")
    suspend fun webDownloads(
        @Query("bypass_cache") bypassCache: Boolean = true,
        @Query("limit") limit: Int = 1000,
        @Query("files") files: Boolean = true
    ): Response<ApiResponse<List<RemoteItem>>>

    @GET("v1/api/usenet/mylist")
    suspend fun usenetDownloads(
        @Query("bypass_cache") bypassCache: Boolean = true,
        @Query("limit") limit: Int = 1000,
        @Query("files") files: Boolean = true
    ): Response<ApiResponse<List<RemoteItem>>>

    @GET("v1/api/downloads/search")
    suspend fun search(
        @Query("query") query: String,
        @Query("files") files: Boolean = true,
        @Query("limit") limit: Int = 200
    ): Response<ApiResponse<List<SearchItem>>>

    @Multipart
    @POST("v1/api/torrents/createtorrent")
    suspend fun createTorrentMagnet(
        @Part("magnet") magnet: RequestBody,
        @Part("seed") seed: RequestBody,
        @Part("allow_zip") allowZip: RequestBody,
        @Part("as_queued") asQueued: RequestBody,
        @Part("add_only_if_cached") addOnlyIfCached: RequestBody
    ): Response<ApiResponse<Any>>

    @Multipart
    @POST("v1/api/torrents/createtorrent")
    suspend fun createTorrentFile(
        @Part file: MultipartBody.Part,
        @Part("seed") seed: RequestBody,
        @Part("allow_zip") allowZip: RequestBody,
        @Part("as_queued") asQueued: RequestBody
    ): Response<ApiResponse<Any>>

    @Multipart
    @POST("v1/api/webdl/createwebdownload")
    suspend fun createWebDownload(
        @Part("link") link: RequestBody,
        @Part("password") password: RequestBody?,
        @Part("as_queued") asQueued: RequestBody,
        @Part("add_only_if_cached") addOnlyIfCached: RequestBody
    ): Response<ApiResponse<Any>>

    @Multipart
    @POST("v1/api/usenet/createusenetdownload")
    suspend fun createUsenetLink(
        @Part("link") link: RequestBody,
        @Part("password") password: RequestBody?,
        @Part("as_queued") asQueued: RequestBody
    ): Response<ApiResponse<Any>>

    @Multipart
    @POST("v1/api/usenet/createusenetdownload")
    suspend fun createUsenetFile(
        @Part file: MultipartBody.Part,
        @Part("as_queued") asQueued: RequestBody
    ): Response<ApiResponse<Any>>

    @POST("v1/api/torrents/controltorrent")
    suspend fun controlTorrent(@Body body: ControlTorrentBody): Response<ApiResponse<Any>>

    @POST("v1/api/webdl/controlwebdownload")
    suspend fun controlWeb(@Body body: ControlWebBody): Response<ApiResponse<Any>>

    @POST("v1/api/usenet/controlusenetdownload")
    suspend fun controlUsenet(@Body body: ControlUsenetBody): Response<ApiResponse<Any>>

    @PUT("v1/api/torrents/edittorrent")
    suspend fun editTorrent(@Body body: EditTorrentBody): Response<ApiResponse<Any>>

    @PUT("v1/api/webdl/editwebdownload")
    suspend fun editWeb(@Body body: EditWebBody): Response<ApiResponse<Any>>

    @PUT("v1/api/usenet/editusenetdownload")
    suspend fun editUsenet(@Body body: EditUsenetBody): Response<ApiResponse<Any>>

    // requestdl requires the token as a query parameter per the official docs.
    @GET("v1/api/torrents/requestdl")
    suspend fun torrentDownloadLink(
        @Query("token") token: String,
        @Query("torrent_id") torrentId: Long,
        @Query("file_id") fileId: Int?,
        @Query("zip_link") zipLink: Boolean?,
        @Query("append_name") appendName: Boolean = true
    ): Response<ApiResponse<String>>

    @GET("v1/api/webdl/requestdl")
    suspend fun webDownloadLink(
        @Query("token") token: String,
        @Query("web_id") webId: Long,
        @Query("file_id") fileId: Int?,
        @Query("zip_link") zipLink: Boolean?,
        @Query("append_name") appendName: Boolean = true
    ): Response<ApiResponse<String>>

    @GET("v1/api/usenet/requestdl")
    suspend fun usenetDownloadLink(
        @Query("token") token: String,
        @Query("usenet_id") usenetId: Long,
        @Query("file_id") fileId: Int?,
        @Query("zip_link") zipLink: Boolean?,
        @Query("append_name") appendName: Boolean = true
    ): Response<ApiResponse<String>>

    @GET("v1/api/stream/createstream")
    suspend fun createStream(
        @Query("id") id: Long,
        @Query("file_id") fileId: Int?,
        @Query("type") type: String
    ): Response<ApiResponse<StreamData>>

    @GET("v1/api/queued/getqueued")
    suspend fun queued(
        @Query("type") type: String,
        @Query("bypass_cache") bypassCache: Boolean = true,
        @Query("limit") limit: Int = 200
    ): Response<ApiResponse<List<QueuedItem>>>

    @POST("v1/api/queued/controlqueued")
    suspend fun controlQueued(@Body body: ControlQueuedBody): Response<ApiResponse<Any>>

    @GET("v1/api/notifications/mynotifications")
    suspend fun notifications(
        @Query("bypass_cache") bypassCache: Boolean = true
    ): Response<ApiResponse<List<TorboxNotification>>>

    @POST("v1/api/notifications/clear")
    suspend fun clearNotifications(): Response<ApiResponse<Any>>

    @POST("v1/api/notifications/test")
    suspend fun testNotification(): Response<ApiResponse<Any>>
}

/** /downloads/search rows carry download_type plus the usual item fields. */
data class SearchItem(
    @com.google.gson.annotations.SerializedName("download_type") val downloadType: String? = null,
    val id: Long = 0,
    val name: String? = null,
    val hash: String? = null,
    val size: Long = 0,
    val active: Boolean = false,
    @com.google.gson.annotations.SerializedName("created_at") val createdAt: String? = null,
    @com.google.gson.annotations.SerializedName("download_state") val downloadState: String? = null,
    val progress: Double = 0.0,
    @com.google.gson.annotations.SerializedName("download_speed") val downloadSpeed: Long = 0,
    val eta: Long = 0,
    @com.google.gson.annotations.SerializedName("expires_at") val expiresAt: String? = null,
    val files: List<DownloadFile>? = null,
    val cached: Boolean = false,
    val tags: List<String>? = null,
    val airlocked: Boolean = false
) {
    fun toDomain(): DownloadItem = DownloadItem(
        type = ItemType.fromApi(downloadType), id = id,
        name = name?.takeIf { it.isNotBlank() } ?: "Untitled #$id",
        size = size, progress = progress.coerceIn(0.0, 1.0),
        state = downloadState ?: "unknown", downloadSpeed = downloadSpeed,
        uploadSpeed = 0, eta = eta, createdAt = createdAt, expiresAt = expiresAt,
        cached = cached, airlocked = airlocked, tags = tags.orEmpty(),
        files = files.orEmpty(), seeds = null, peers = null, ratio = null,
        downloadFinished = progress >= 1.0, downloadPresent = cached,
        active = active, magnet = null, originalUrl = null, hash = hash
    )
}
