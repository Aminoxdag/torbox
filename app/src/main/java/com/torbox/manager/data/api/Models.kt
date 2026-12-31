package com.torbox.manager.data.api

import com.google.gson.annotations.SerializedName

data class ApiResponse<T>(
    val success: Boolean = false,
    val error: String? = null,
    val detail: String? = null,
    val data: T? = null
)

data class UserData(
    val id: Long = 0,
    val email: String? = null,
    @SerializedName("base_email") val baseEmail: String? = null,
    val plan: Int = 0,
    @SerializedName("is_subscribed") val isSubscribed: Boolean = false,
    @SerializedName("premium_expires_at") val premiumExpiresAt: String? = null,
    @SerializedName("cooldown_until") val cooldownUntil: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("total_bytes_downloaded") val totalBytesDownloaded: Long = 0,
    @SerializedName("total_bytes_uploaded") val totalBytesUploaded: Long = 0,
    @SerializedName("torrents_downloaded") val torrentsDownloaded: Long = 0,
    @SerializedName("web_downloads_downloaded") val webDownloadsDownloaded: Long = 0,
    @SerializedName("usenet_downloads_downloaded") val usenetDownloadsDownloaded: Long = 0,
    @SerializedName("additional_concurrent_slots") val additionalConcurrentSlots: Int = 0,
    @SerializedName("long_term_storage") val longTermStorage: Boolean = false,
    @SerializedName("long_term_seeding") val longTermSeeding: Boolean = false
) {
    val planName: String
        get() = when (plan) {
            1 -> "Essential"
            2 -> "Pro"
            3 -> "Standard"
            else -> "Free"
        }
}

data class UserStats(
    val general: GeneralStats? = null,
    val bandwidth: List<BandwidthPoint>? = null
)

data class GeneralStats(
    @SerializedName("total_downloaded") val totalDownloaded: Long = 0,
    @SerializedName("total_uploaded") val totalUploaded: Long = 0,
    val ratio: Double = 0.0,
    @SerializedName("total_items_downloaded") val totalItemsDownloaded: Long = 0,
    @SerializedName("airlocked_downloads") val airlockedDownloads: Long = 0,
    @SerializedName("airlock_storage_limit") val airlockStorageLimit: Long = 0
)

data class BandwidthPoint(
    val date: String? = null,
    @SerializedName("bytes_downloaded") val bytesDownloaded: Long = 0
)

data class DownloadFile(
    val id: Int = 0,
    val name: String? = null,
    @SerializedName("short_name") val shortName: String? = null,
    val size: Long = 0,
    val mimetype: String? = null,
    val infected: Boolean = false,
    val zipped: Boolean = false
) {
    val displayName: String get() = shortName?.takeIf { it.isNotBlank() } ?: name?.substringAfterLast('/') ?: "File $id"
    val isVideo: Boolean
        get() = mimetype?.startsWith("video/") == true ||
            displayName.substringAfterLast('.', "").lowercase() in
            setOf("mkv", "mp4", "avi", "mov", "webm", "m4v", "ts", "wmv", "mpg", "mpeg")
}

/** One row from /torrents/mylist, /webdl/mylist or /usenet/mylist (fields are a superset). */
data class RemoteItem(
    val id: Long = 0,
    val name: String? = null,
    val hash: String? = null,
    val size: Long = 0,
    val active: Boolean = false,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null,
    @SerializedName("download_state") val downloadState: String? = null,
    val seeds: Int? = null,
    val peers: Int? = null,
    val ratio: Double? = null,
    val progress: Double = 0.0,
    @SerializedName("download_speed") val downloadSpeed: Long = 0,
    @SerializedName("upload_speed") val uploadSpeed: Long = 0,
    val eta: Long = 0,
    @SerializedName("expires_at") val expiresAt: String? = null,
    @SerializedName("download_present") val downloadPresent: Boolean = false,
    @SerializedName("download_finished") val downloadFinished: Boolean = false,
    val files: List<DownloadFile>? = null,
    val cached: Boolean = false,
    val magnet: String? = null,
    @SerializedName("original_url") val originalUrl: String? = null,
    val tracker: String? = null,
    val tags: List<String>? = null,
    val airlocked: Boolean = false,
    @SerializedName("allow_zipped") val allowZipped: Boolean = false,
    val error: String? = null
)

enum class ItemType(val apiName: String, val label: String) {
    TORRENT("torrent", "Torrent"),
    WEBDL("webdl", "Web download"),
    USENET("usenet", "Usenet");

    companion object {
        fun fromApi(name: String?): ItemType = entries.firstOrNull { it.apiName == name } ?: TORRENT
    }
}

/** Unified domain item used across the whole UI. */
data class DownloadItem(
    val type: ItemType,
    val id: Long,
    val name: String,
    val size: Long,
    val progress: Double,
    val state: String,
    val downloadSpeed: Long,
    val uploadSpeed: Long,
    val eta: Long,
    val createdAt: String?,
    val expiresAt: String?,
    val cached: Boolean,
    val airlocked: Boolean,
    val tags: List<String>,
    val files: List<DownloadFile>,
    val seeds: Int?,
    val peers: Int?,
    val ratio: Double?,
    val downloadFinished: Boolean,
    val downloadPresent: Boolean,
    val active: Boolean,
    val magnet: String?,
    val originalUrl: String?,
    val hash: String?
) {
    val key: String get() = "${type.apiName}:$id"
    val isCompleted: Boolean
        get() = downloadFinished || progress >= 1.0 ||
            state.lowercase() in setOf("completed", "cached", "seeding", "uploading")
    val isDownloading: Boolean
        get() = !isCompleted && state.lowercase() in
            setOf("downloading", "metadl", "checkingresumedata", "queued", "stalled", "paused")
    val mainVideoFile: DownloadFile?
        get() = files.filter { it.isVideo }.maxByOrNull { it.size }
            ?: files.maxByOrNull { it.size }
}

fun RemoteItem.toDomain(type: ItemType): DownloadItem = DownloadItem(
    type = type,
    id = id,
    name = name?.takeIf { it.isNotBlank() } ?: "Untitled ${type.label} #$id",
    size = size,
    progress = progress.coerceIn(0.0, 1.0),
    state = downloadState ?: if (downloadFinished) "completed" else "unknown",
    downloadSpeed = downloadSpeed,
    uploadSpeed = uploadSpeed,
    eta = eta,
    createdAt = createdAt,
    expiresAt = expiresAt,
    cached = cached,
    airlocked = airlocked,
    tags = tags.orEmpty(),
    files = files.orEmpty(),
    seeds = seeds,
    peers = peers,
    ratio = ratio,
    downloadFinished = downloadFinished,
    downloadPresent = downloadPresent,
    active = active,
    magnet = magnet,
    originalUrl = originalUrl,
    hash = hash
)

data class QueuedItem(
    val id: Long = 0,
    @SerializedName("created_at") val createdAt: String? = null,
    val name: String? = null,
    val type: String? = null,
    val hash: String? = null,
    val magnet: String? = null
)

data class TorboxNotification(
    val id: Long = 0,
    @SerializedName("created_at") val createdAt: String? = null,
    val title: String? = null,
    val message: String? = null
)

data class StreamData(
    @SerializedName("hls_url") val hlsUrl: String? = null,
    @SerializedName("webdav_url") val webdavUrl: String? = null,
    val name: String? = null,
    @SerializedName("short_name") val shortName: String? = null,
    val size: Long = 0,
    val mimetype: String? = null
)

// ---- Request bodies ----
data class ControlTorrentBody(val operation: String, @SerializedName("torrent_id") val torrentId: Long)
data class ControlWebBody(val operation: String, @SerializedName("webdl_id") val webdlId: Long)
data class ControlUsenetBody(val operation: String, @SerializedName("usenet_id") val usenetId: Long)
data class ControlQueuedBody(val operation: String, @SerializedName("queued_id") val queuedId: Long)

data class EditTorrentBody(
    @SerializedName("torrent_id") val torrentId: Long,
    val name: String? = null,
    val tags: List<String>? = null,
    val airlocked: Boolean? = null
)

data class EditWebBody(
    @SerializedName("webdl_id") val webdlId: Long,
    val name: String? = null,
    val tags: List<String>? = null,
    val airlocked: Boolean? = null
)

data class EditUsenetBody(
    @SerializedName("usenet_download_id") val usenetDownloadId: Long,
    val name: String? = null,
    val tags: List<String>? = null,
    val airlocked: Boolean? = null
)
