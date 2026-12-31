package com.torbox.manager.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "\u20660 B\u2069"
    val units = arrayOf("B", "KB", "MB", "GB", "TB", "PB")
    val digitGroups = (ln(bytes.toDouble()) / ln(1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(digitGroups.toDouble())
    val text = if (digitGroups == 0) "$bytes B"
    else String.format(Locale.US, "%.2f %s", value, units[digitGroups])
    return "\u2066" + text + "\u2069"
}

fun formatSpeed(bytesPerSecond: Long): String =
    if (bytesPerSecond <= 0) "—" else "${formatBytes(bytesPerSecond)}/s"

fun formatEta(seconds: Long): String {
    if (seconds <= 0) return "—"
    val d = seconds / 86400
    val h = (seconds % 86400) / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return when {
        d > 0 -> "${d}d ${h}h"
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${s}s"
        else -> "${s}s"
    }
}

private val dateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

private val dateTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", Locale.ENGLISH)

fun formatDate(iso: String?): String = parseInstant(iso)?.let {
    "\u2066" + dateFormatter.format(it.atZone(ZoneId.systemDefault())) + "\u2069"
} ?: "—"

fun formatDateTime(iso: String?): String = parseInstant(iso)?.let {
    "\u2066" + dateTimeFormatter.format(it.atZone(ZoneId.systemDefault())) + "\u2069"
} ?: "—"

fun relativeTime(iso: String?): String {
    val instant = parseInstant(iso) ?: return "—"
    val seconds = (System.currentTimeMillis() - instant.toEpochMilli()) / 1000
    return when {
        seconds < 60 -> "just now"
        seconds < 3600 -> "${seconds / 60}m ago"
        seconds < 86400 -> "${seconds / 3600}h ago"
        seconds < 86400 * 30 -> "${seconds / 86400}d ago"
        else -> formatDate(iso)
    }
}

fun daysUntil(iso: String?): Long? {
    val instant = parseInstant(iso) ?: return null
    return (instant.toEpochMilli() - System.currentTimeMillis()) / 86_400_000
}

private fun parseInstant(iso: String?): Instant? =
    iso?.takeIf { it.isNotBlank() }?.let { runCatching { Instant.parse(it) }.getOrNull() }

private val episodeRegex = Regex("""(?i)\bS\d{1,2}E\d{1,3}\b|\bseason[\s._-]?\d+\b|\b\d{1,2}x\d{2}\b""")
private val yearRegex = Regex("""\b(19|20)\d{2}\b""")

fun isTvShow(name: String): Boolean = episodeRegex.containsMatchIn(name)

fun cleanTitle(name: String): String {
    var title = name.substringBeforeLast('.', name)
    title = title.replace(Regex("""(?i)\b(2160p|1080p|720p|480p|4k|uhd|hdr10?\+?|dolby|vision|atmos|bluray|blu-ray|web-dl|webrip|hdtv|remux|x26[45]|h\.?26[45]|hevc|aac|dts|truehd|10bit|multi|dual|amzn|nf|dsnp|hmax|atvp|proper|repack|internal|limited|uncut|extended|complete|pack)\b.*$"""), "")
    title = title.replace('.', ' ').replace('_', ' ').replace(Regex("""\s+"""), " ").trim(' ', '-', '[', ']')
    return title.ifBlank { name }
}

fun extractYear(name: String): String? = yearRegex.find(name)?.value

fun extractQuality(name: String): String? =
    Regex("""(?i)\b(2160p|1080p|720p|480p)\b""").find(name)?.value?.lowercase()
        ?: if (Regex("""(?i)\b4k\b""").containsMatchIn(name)) "2160p" else null

fun prettyState(state: String): String = when (state.lowercase()) {
    "downloading" -> "Downloading"
    "completed", "cached" -> "Completed"
    "seeding", "uploading" -> "Seeding"
    "paused" -> "Paused"
    "stalled" -> "Stalled"
    "queued" -> "Queued"
    "metadl" -> "Fetching metadata"
    "checkingresumedata" -> "Checking"
    "error", "failed" -> "Error"
    "expired" -> "Expired"
    else -> state.replaceFirstChar { it.uppercase() }
}

/** Best human title: cleaned item name, falling back to the main file name
 *  when the item name is only quality tokens like "1080p WEB-DL [5.7GB]". */
fun displayTitle(item: com.torbox.manager.data.api.DownloadItem): String {
    val cleaned = cleanTitle(item.name)
    val letters = cleaned.count { it.isLetter() }
    if (letters >= 3) return cleaned
    val file = item.mainVideoFile?.displayName
    if (file != null) {
        val fromFile = cleanTitle(file)
        if (fromFile.count { it.isLetter() } >= 3) return fromFile
    }
    return cleaned.ifBlank { item.name }
}
