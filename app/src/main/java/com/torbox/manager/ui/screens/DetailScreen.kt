package com.torbox.manager.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.C
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import kotlin.random.Random
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.torbox.manager.data.api.DownloadFile
import com.torbox.manager.data.api.DownloadItem
import com.torbox.manager.data.api.ItemType
import com.torbox.manager.ui.AnimatedProgress
import com.torbox.manager.data.local.PlayerMode
import com.torbox.manager.ui.AppViewModel
import com.torbox.manager.ui.LocalStrings
import com.torbox.manager.ui.Chip
import com.torbox.manager.ui.CoverArt
import com.torbox.manager.ui.GhostButton
import com.torbox.manager.ui.PremiumCard
import com.torbox.manager.ui.PrimaryButton
import com.torbox.manager.ui.SectionHeader
import com.torbox.manager.ui.StatusPill
import com.torbox.manager.ui.theme.TorboxColors
import com.torbox.manager.util.cleanTitle
import com.torbox.manager.util.displayTitle
import com.torbox.manager.util.extractQuality
import com.torbox.manager.util.extractYear
import com.torbox.manager.util.formatBytes
import com.torbox.manager.util.formatDate
import com.torbox.manager.util.formatEta
import com.torbox.manager.util.formatSpeed
import kotlinx.coroutines.launch

@Composable
fun DetailScreen(
    item: DownloadItem,
    viewModel: AppViewModel,
    onBack: () -> Unit,
    onPlay: (String, String, String) -> Unit = { _, _, _ -> }
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val favorites by viewModel.favorites.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val itemCategories by viewModel.itemCategories.collectAsState()
    val isFavorite = favorites.any { it.type == item.type.apiName && it.itemId == item.id }
    val assignedCategoryIds = itemCategories
        .filter { it.type == item.type.apiName && it.itemId == item.id }
        .map { it.categoryId }.toSet()

    var confirmDelete by remember { mutableStateOf(false) }
    var renameText by remember(item.id) { mutableStateOf(item.name) }
    var tagsText by remember(item.id) { mutableStateOf(item.tags.joinToString(", ")) }
    var busy by remember { mutableStateOf(false) }
    val playerMode by viewModel.playerMode.collectAsState()
    var askFile by remember { mutableStateOf<DownloadFile?>(null) }
    // Muted random-clip preview inside the poster. The link is requested
    // only after opening this film, nothing is cached or saved, and the
    // player is released when leaving the screen.
    var previewUrl by remember(item.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(item.id) {
        if (item.isCompleted && item.mainVideoFile != null) {
            val sample = item.files.firstOrNull {
                it.displayName.contains("sample", ignoreCase = true) &&
                    it.size in 1..500_000_000
            }
            previewUrl = viewModel.downloadLink(item, (sample ?: item.mainVideoFile)?.id)
        }
    }
    var showAskPlayer by remember { mutableStateOf(false) }

    fun copy(text: String, label: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        viewModel.showMessage("$label copied. TorBox links expire after a few hours.")
    }

    fun openUrl(url: String, mime: String? = null) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            if (mime != null) intent.setDataAndType(Uri.parse(url), mime)
            context.startActivity(intent)
        }.onFailure { viewModel.showMessage("No app found to open that link.") }
    }

    fun playInternal(file: DownloadFile?) {
        busy = true
        scope.launch {
            val url = viewModel.streamUrl(item, file?.id)
            busy = false
            if (url != null) onPlay(url, displayTitle(item), file?.displayName ?: item.mainVideoFile?.displayName ?: item.name)
        }
    }

    /**
     * External player chosen by the user (QuantumMPV, VLC, ...). Uses the
     * direct CDN file link — not HLS, which Essential plans cannot use —
     * with the real file MIME type so players recognise it, and always
     * shows Android's app chooser.
     */
    fun playExternal(file: DownloadFile?) {
        busy = true
        scope.launch {
            val url = viewModel.downloadLink(item, file?.id)
            busy = false
            if (url != null) {
                val name = file?.displayName ?: item.mainVideoFile?.displayName ?: item.name
                val mime = when (name.substringAfterLast('.', "").lowercase()) {
                    "mp4", "m4v" -> "video/mp4"
                    "mkv" -> "video/x-matroska"
                    "avi" -> "video/x-msvideo"
                    "mov" -> "video/quicktime"
                    "webm" -> "video/webm"
                    "ts" -> "video/mp2t"
                    "wmv" -> "video/x-ms-wmv"
                    else -> "video/*"
                }
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(Uri.parse(url), mime)
                        putExtra(Intent.EXTRA_TITLE, displayTitle(item))
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(
                        Intent.createChooser(intent, strings.externalPlayer)
                    )
                }.onFailure {
                    viewModel.showMessage("لا يوجد مشغّل فيديو على الجهاز يفتح هذا الملف.")
                }
            }
        }
    }

    fun playFile(file: DownloadFile?) {
        when (playerMode) {
            PlayerMode.INTERNAL -> playInternal(file)
            PlayerMode.EXTERNAL -> playExternal(file)
            PlayerMode.ASK -> {
                askFile = file
                showAskPlayer = true
            }
        }
    }

    fun copyFileLink(file: DownloadFile?, zip: Boolean = false) {
        busy = true
        scope.launch {
            val url = viewModel.downloadLink(item, file?.id, zip)
            busy = false
            if (url != null) copy(url, "Download link")
        }
    }

    fun downloadFile(file: DownloadFile?) {
        busy = true
        scope.launch {
            val url = viewModel.downloadLink(item, file?.id)
            busy = false
            if (url != null) openUrl(url)
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    item.type.label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { viewModel.toggleFavorite(item) }) {
                    Icon(
                        if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) TorboxColors.Danger
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            // Name above, wide video-sized preview, info below.
            Text(
                displayTitle(item),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black
            )
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black)
            ) {
                CoverArt(item, Modifier.fillMaxSize())
                previewUrl?.let { url -> PosterPreview(url) }
            }
            Spacer(Modifier.height(12.dp))
            Column {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        listOfNotNull(
                            extractYear(item.name),
                            extractQuality(item.name)?.uppercase(),
                            formatBytes(item.size),
                            "${item.files.size} files"
                        ).joinToString("  ·  "),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    StatusPill(item)
                    if (item.isDownloading) {
                        Spacer(Modifier.height(12.dp))
                        AnimatedProgress(item.progress.toFloat())
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${(item.progress * 100).toInt()}% · ${formatSpeed(item.downloadSpeed)} · ETA ${formatEta(item.eta)}",
                            color = TorboxColors.Info,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
            }
            Spacer(Modifier.height(18.dp))
            PrimaryButton(
                text = if (busy) strings.preparingStream else strings.play,
                onClick = { playFile(item.mainVideoFile) },
                icon = Icons.Filled.PlayArrow,
                loading = busy,
                enabled = item.isCompleted && item.files.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton(
                    strings.copyLink,
                    onClick = { copyFileLink(item.mainVideoFile) },
                    icon = Icons.Filled.ContentCopy,
                    modifier = Modifier.weight(1f)
                )
                GhostButton(
                    strings.download,
                    onClick = { downloadFile(item.mainVideoFile) },
                    icon = Icons.Filled.Download,
                    modifier = Modifier.weight(1f)
                )
                GhostButton(
                    "ZIP",
                    onClick = { copyFileLink(null, zip = true) },
                    icon = Icons.Filled.Share,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            GhostButton(
                strings.externalPlayer,
                onClick = { playExternal(item.mainVideoFile) },
                icon = Icons.Filled.PlayArrow,
                modifier = Modifier.fillMaxWidth()
            )
            if (!item.isCompleted) {
                Spacer(Modifier.height(8.dp))
                Text(
                    strings.streamUnlocks,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        item {
            SectionHeader(strings.details)
            PremiumCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    DetailRow(strings.fullName, item.name)
                    DetailRow(strings.size, formatBytes(item.size))
                    DetailRow(strings.added, formatDate(item.createdAt))
                    DetailRow(strings.expires, item.expiresAt?.let { formatDate(it) } ?: "—")
                    DetailRow(strings.cachedOnTorbox, if (item.cached) strings.yes else strings.no)
                    DetailRow(strings.yesNoAirlocked, if (item.airlocked) strings.yes else strings.no)
                    item.seeds?.let { DetailRow("Seeds / peers", "$it / ${item.peers ?: 0}") }
                    item.ratio?.let { DetailRow("Ratio", String.format("%.2f", it)) }
                    if (item.downloadSpeed > 0) {
                        DetailRow("Download speed", formatSpeed(item.downloadSpeed))
                    }
                    if (item.uploadSpeed > 0) {
                        DetailRow("Upload speed", formatSpeed(item.uploadSpeed))
                    }
                    item.hash?.let { DetailRow("Hash", it) }
                    if (item.tags.isNotEmpty()) DetailRow("Tags", item.tags.joinToString(", "))
                }
            }
        }

        item {
            SectionHeader(strings.manage)
            PremiumCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GhostButton(
                            if (item.airlocked) strings.removeAirlock else strings.airlockIt,
                            onClick = {
                                viewModel.editItem(item, null, null, !item.airlocked)
                            },
                            icon = if (item.airlocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                            modifier = Modifier.weight(1f)
                        )
                        if (item.type == ItemType.TORRENT) {
                            GhostButton(
                                strings.reannounce,
                                onClick = { viewModel.control(item, "reannounce") },
                                icon = Icons.Filled.Refresh,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (item.type == ItemType.TORRENT &&
                        item.state.lowercase() in setOf("paused", "stalled", "error", "failed")
                    ) {
                        Spacer(Modifier.height(10.dp))
                        GhostButton(
                            strings.resumeTorrent,
                            onClick = { viewModel.control(item, "resume") },
                            icon = Icons.Filled.RestartAlt,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        label = { Text(strings.rename) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TorboxColors.Primary
                        )
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = tagsText,
                        onValueChange = { tagsText = it },
                        label = { Text(strings.tags) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TorboxColors.Primary
                        )
                    )
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton(
                        text = strings.saveNameTags,
                        onClick = {
                            viewModel.editItem(
                                item,
                                renameText.trim().takeIf { it.isNotBlank() && it != item.name },
                                tagsText.split(',').map { it.trim() }.filter { it.isNotBlank() },
                                null
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (categories.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Text(
                            strings.localCategories,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(categories, key = { it.id }) { category ->
                                Chip(category.name, category.id in assignedCategoryIds) {
                                    viewModel.toggleItemCategory(item, category.id)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { SectionHeader("${strings.files} (${item.files.size})") }
        if (item.files.isEmpty()) {
            item {
                Text(
                    "File list appears when TorBox has the metadata.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            items(item.files.sortedByDescending { it.size }, key = { it.id }) { file ->
                PremiumCard(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(15.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                file.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                listOfNotNull(
                                    formatBytes(file.size),
                                    file.mimetype,
                                    if (file.infected) "flagged" else null
                                ).joinToString("  ·  "),
                                color = if (file.infected) TorboxColors.Danger
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (file.isVideo && item.isCompleted) {
                            IconButton(onClick = { playFile(file) }) {
                                Icon(
                                    Icons.Filled.PlayArrow, contentDescription = "Play file",
                                    tint = TorboxColors.Primary
                                )
                            }
                        }
                        IconButton(onClick = { copyFileLink(file) }) {
                            Icon(
                                Icons.Filled.ContentCopy, contentDescription = "Copy file link",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { downloadFile(file) }) {
                            Icon(
                                Icons.Filled.Download, contentDescription = "Download file",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(10.dp))
            GhostButton(
                strings.deleteFromTorbox,
                onClick = { confirmDelete = true },
                icon = Icons.Filled.Delete,
                danger = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(110.dp))
        }
    }

    if (showAskPlayer) {
        AlertDialog(
            onDismissRequest = { showAskPlayer = false },
            title = { Text(if (strings.play == "تشغيل") "تشغيل الفيديو" else "Play video") },
            text = {
                Text(
                    if (strings.play == "تشغيل")
                        "اختر المشغّل. تقدر تثبّت اختيارك من الإعدادات ← المشغّل."
                    else
                        "Choose a player. You can set a default in Settings."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showAskPlayer = false
                    playExternal(askFile)
                }) { Text(strings.externalPlayer) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAskPlayer = false
                    playInternal(askFile)
                }) {
                    Text(if (strings.play == "تشغيل") "داخل التطبيق" else "In app")
                }
            }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this download?") },
            text = {
                Text(
                    "“${displayTitle(item)}” will be permanently deleted from your " +
                        "TorBox account. This cannot be undone."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.control(item, "delete")
                    onBack()
                }) { Text("Delete", color = TorboxColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row {
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(16.dp))
        Text(
            value,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium.copy(
                textDirection = TextDirection.ContentOrLtr
            ),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1.4f)
        )
    }
}


@Composable
private fun PosterPreview(url: String) {
    val context = LocalContext.current
    var ready by remember(url) { mutableStateOf(false) }
    val player = remember(url) {
        ExoPlayer.Builder(context)
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(1_500, 4_000, 500, 1_000)
                    .setPrioritizeTimeOverSizeThresholds(true)
                    .build()
            )
            .setTrackSelector(
                DefaultTrackSelector(context).apply {
                    setParameters(
                        buildUponParameters()
                            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                            .setMaxVideoSize(854, 480)
                    )
                }
            )
            .build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_OFF
            setMediaItem(MediaItem.fromUri(url))
            prepare()
            playWhenReady = true
            val exo = this
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_READY && !ready) {
                        ready = true
                        val duration = exo.duration
                        if (duration > 20_000) {
                            exo.seekTo(Random.nextLong(duration / 20, duration * 9 / 10))
                        }
                    }
                }
            })
        }
    }
    // A fresh random 10-second clip every 10 seconds.
    LaunchedEffect(player) {
        while (true) {
            delay(10_000)
            if (!ready) continue
            val duration = player.duration
            if (duration > 20_000) {
                player.seekTo(Random.nextLong(duration / 20, duration * 9 / 10))
            } else if (duration > 0) {
                player.seekTo(0)
            }
        }
    }
    DisposableEffect(player) {
        onDispose {
            player.stop()
            player.release()
        }
    }
    if (ready) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    this.player = player
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}
