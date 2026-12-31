package com.torbox.manager.data

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.torbox.manager.data.api.ApiResponse
import com.torbox.manager.data.api.ControlQueuedBody
import com.torbox.manager.data.api.ControlTorrentBody
import com.torbox.manager.data.api.ControlUsenetBody
import com.torbox.manager.data.api.ControlWebBody
import com.torbox.manager.data.api.DownloadItem
import com.torbox.manager.data.api.EditTorrentBody
import com.torbox.manager.data.api.EditUsenetBody
import com.torbox.manager.data.api.EditWebBody
import com.torbox.manager.data.api.ItemType
import com.torbox.manager.data.api.QueuedItem
import com.torbox.manager.data.api.StreamData
import com.torbox.manager.data.api.TorboxApi
import com.torbox.manager.data.api.TorboxNotification
import com.torbox.manager.data.api.UserData
import com.torbox.manager.data.api.UserStats
import com.torbox.manager.data.api.toDomain
import com.torbox.manager.data.local.LibraryDao
import com.torbox.manager.data.local.SnapshotEntity
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import java.io.IOException

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T, val detail: String?) : ApiResult<T>
    data class Failure(val message: String, val code: Int = 0, val errorCode: String? = null) :
        ApiResult<Nothing>
}

class TorboxRepository(
    private val api: TorboxApi,
    private val apiKeyProvider: () -> String?,
    private val dao: LibraryDao
) {
    private val gson = Gson()

    suspend fun validateKey(): ApiResult<UserData> = call { api.me() }
    suspend fun user(): ApiResult<UserData> = call { api.me() }
    suspend fun stats(): ApiResult<UserStats> = call { api.stats() }

    /** Loads torrents + web downloads + usenet in parallel and merges them. */
    suspend fun allItems(): ApiResult<List<DownloadItem>> = coroutineScope {
        val torrents = async { call { api.torrents() } }
        val web = async { call { api.webDownloads() } }
        val usenet = async { call { api.usenetDownloads() } }
        val results = listOf(
            torrents.await() to ItemType.TORRENT,
            web.await() to ItemType.WEBDL,
            usenet.await() to ItemType.USENET
        )
        val failure = results.firstOrNull { it.first is ApiResult.Failure }?.first
        val items = results.flatMap { (result, type) ->
            (result as? ApiResult.Success)?.data.orEmpty().map { it.toDomain(type) }
        }.sortedByDescending { it.createdAt ?: "" }
        when {
            items.isNotEmpty() -> {
                runCatching {
                    dao.saveSnapshot(
                        SnapshotEntity(
                            json = gson.toJson(items),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
                ApiResult.Success(items, null)
            }
            failure is ApiResult.Failure -> failure
            else -> ApiResult.Success(emptyList(), null)
        }
    }

    suspend fun cachedItems(): List<DownloadItem> = runCatching {
        val snapshot = dao.snapshot() ?: return emptyList()
        val type = object : TypeToken<List<DownloadItem>>() {}.type
        gson.fromJson<List<DownloadItem>>(snapshot.json, type) ?: emptyList()
    }.getOrDefault(emptyList())

    suspend fun clearCache() = dao.clearSnapshot()

    suspend fun search(query: String): ApiResult<List<DownloadItem>> =
        when (val result = call { api.search(query) }) {
            is ApiResult.Success -> ApiResult.Success(result.data.map { it.toDomain() }, result.detail)
            is ApiResult.Failure -> result
        }

    suspend fun addMagnet(magnet: String, asQueued: Boolean, onlyCached: Boolean): ApiResult<Any> =
        call {
            api.createTorrentMagnet(
                magnet = text(magnet), seed = text("1"), allowZip = text("true"),
                asQueued = text(asQueued.toString()), addOnlyIfCached = text(onlyCached.toString())
            )
        }

    suspend fun addTorrentFile(fileName: String, bytes: ByteArray, asQueued: Boolean): ApiResult<Any> =
        call {
            api.createTorrentFile(
                file = MultipartBody.Part.createFormData(
                    "file", fileName,
                    bytes.toRequestBody("application/x-bittorrent".toMediaType())
                ),
                seed = text("1"), allowZip = text("true"), asQueued = text(asQueued.toString())
            )
        }

    suspend fun addWebLink(link: String, password: String?, asQueued: Boolean, onlyCached: Boolean): ApiResult<Any> =
        call {
            api.createWebDownload(
                link = text(link),
                password = password?.takeIf { it.isNotBlank() }?.let { text(it) },
                asQueued = text(asQueued.toString()),
                addOnlyIfCached = text(onlyCached.toString())
            )
        }

    suspend fun addUsenetLink(link: String, password: String?, asQueued: Boolean): ApiResult<Any> =
        call {
            api.createUsenetLink(
                link = text(link),
                password = password?.takeIf { it.isNotBlank() }?.let { text(it) },
                asQueued = text(asQueued.toString())
            )
        }

    suspend fun addUsenetFile(fileName: String, bytes: ByteArray, asQueued: Boolean): ApiResult<Any> =
        call {
            api.createUsenetFile(
                file = MultipartBody.Part.createFormData(
                    "file", fileName,
                    bytes.toRequestBody("application/x-nzb".toMediaType())
                ),
                asQueued = text(asQueued.toString())
            )
        }

    /**
     * TorBox control operations (official docs):
     * torrents: "delete", "resume", "reannounce" — there is no pause operation.
     * webdl / usenet: "delete" only.
     */
    suspend fun control(item: DownloadItem, operation: String): ApiResult<Any> = call {
        when (item.type) {
            ItemType.TORRENT -> api.controlTorrent(ControlTorrentBody(operation, item.id))
            ItemType.WEBDL -> api.controlWeb(ControlWebBody(operation, item.id))
            ItemType.USENET -> api.controlUsenet(ControlUsenetBody(operation, item.id))
        }
    }

    suspend fun edit(
        item: DownloadItem,
        name: String? = null,
        tags: List<String>? = null,
        airlocked: Boolean? = null
    ): ApiResult<Any> = call {
        when (item.type) {
            ItemType.TORRENT -> api.editTorrent(EditTorrentBody(item.id, name, tags, airlocked))
            ItemType.WEBDL -> api.editWeb(EditWebBody(item.id, name, tags, airlocked))
            ItemType.USENET -> api.editUsenet(EditUsenetBody(item.id, name, tags, airlocked))
        }
    }

    suspend fun downloadLink(item: DownloadItem, fileId: Int?, zip: Boolean = false): ApiResult<String> {
        val token = apiKeyProvider()
            ?: return ApiResult.Failure("Not connected. Add your TorBox API key in Settings.", 401)
        return call {
            when (item.type) {
                ItemType.TORRENT -> api.torrentDownloadLink(token, item.id, fileId, if (zip) true else null)
                ItemType.WEBDL -> api.webDownloadLink(token, item.id, fileId, if (zip) true else null)
                ItemType.USENET -> api.usenetDownloadLink(token, item.id, fileId, if (zip) true else null)
            }
        }
    }

    suspend fun stream(item: DownloadItem, fileId: Int?): ApiResult<StreamData> =
        call { api.createStream(item.id, fileId, item.type.apiName) }

    suspend fun queued(): ApiResult<List<QueuedItem>> = coroutineScope {
        val parts = listOf("torrent", "webdl", "usenet").map { type ->
            async { call { api.queued(type) } }
        }.map { it.await() }
        val items = parts.flatMap { (it as? ApiResult.Success)?.data.orEmpty() }
        val failure = parts.firstOrNull { it is ApiResult.Failure }
        if (items.isEmpty() && failure is ApiResult.Failure) failure
        else ApiResult.Success(items.sortedByDescending { it.createdAt ?: "" }, null)
    }

    suspend fun controlQueued(id: Long, operation: String): ApiResult<Any> =
        call { api.controlQueued(ControlQueuedBody(operation, id)) }

    suspend fun notifications(): ApiResult<List<TorboxNotification>> =
        call { api.notifications() }

    suspend fun clearNotifications(): ApiResult<Any> = call { api.clearNotifications() }
    suspend fun testNotification(): ApiResult<Any> = call { api.testNotification() }

    private fun text(value: String): RequestBody =
        value.toRequestBody("text/plain".toMediaType())

    private suspend fun <T> call(block: suspend () -> Response<ApiResponse<T>>): ApiResult<T> {
        return try {
            val response = block()
            val body = response.body()
            when {
                response.isSuccessful && body?.success == true && body.data != null ->
                    ApiResult.Success(body.data, body.detail)
                response.isSuccessful && body?.success == true ->
                    @Suppress("UNCHECKED_CAST")
                    ApiResult.Success(Unit as T, body.detail)
                else -> {
                    val errorBody = runCatching { response.errorBody()?.string() }.getOrNull()
                    val parsed = errorBody?.let {
                        runCatching {
                            gson.fromJson(it, ApiResponse::class.java)
                        }.getOrNull()
                    }
                    ApiResult.Failure(
                        message = friendlyMessage(
                            response.code(),
                            parsed?.detail ?: body?.detail,
                            parsed?.error ?: body?.error
                        ),
                        code = response.code(),
                        errorCode = parsed?.error ?: body?.error
                    )
                }
            }
        } catch (e: IOException) {
            ApiResult.Failure("Network error. Check your connection and try again.")
        } catch (e: Exception) {
            ApiResult.Failure(e.message?.takeIf { it.isNotBlank() } ?: "Something went wrong.")
        }
    }

    private fun friendlyMessage(code: Int, detail: String?, error: String?): String {
        if (!detail.isNullOrBlank()) return detail
        return when (code) {
            400 -> "TorBox rejected that request. Check the link and try again."
            401 -> "Invalid API key. Check it in Settings and reconnect."
            403 -> "Your TorBox plan does not allow this feature."
            404 -> "That item was not found on TorBox. It may have expired."
            409 -> "That item already exists in your account."
            429 -> "TorBox rate limit reached. Wait a moment and try again."
            in 500..599 -> "TorBox server error ($code). Try again shortly."
            else -> error ?: "Request failed ($code)."
        }
    }
}
