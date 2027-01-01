package com.torbox.manager.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Queue
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.torbox.manager.data.api.DownloadItem
import com.torbox.manager.data.api.ItemType
import com.torbox.manager.ui.AppViewModel
import com.torbox.manager.ui.Chip
import com.torbox.manager.ui.EmptyState
import com.torbox.manager.ui.GhostButton
import com.torbox.manager.ui.ItemCard
import com.torbox.manager.ui.PremiumCard
import com.torbox.manager.ui.PrimaryButton
import com.torbox.manager.ui.SectionHeader
import com.torbox.manager.ui.LocalStrings
import com.torbox.manager.ui.UiState
import com.torbox.manager.ui.theme.TorboxColors
import com.torbox.manager.util.relativeTime

private enum class DownloadFilter { ALL, ACTIVE, COMPLETED, AIRLOCK, TORRENTS, WEB, USENET }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    state: UiState,
    viewModel: AppViewModel,
    showAdd: Boolean,
    onShowAddChange: (Boolean) -> Unit,
    onOpenItem: (DownloadItem) -> Unit
) {
    val strings = LocalStrings.current
    var filter by remember { mutableStateOf(DownloadFilter.ALL) }
    var visibleCount by remember(filter) { mutableStateOf(48) }
    val filtered = remember(state.items, filter) {
        when (filter) {
            DownloadFilter.ALL -> state.items
            DownloadFilter.ACTIVE -> state.items.filter { it.isDownloading }
            DownloadFilter.COMPLETED -> state.items.filter { it.isCompleted }
            DownloadFilter.AIRLOCK -> state.items.filter { it.airlocked }
            DownloadFilter.TORRENTS -> state.items.filter { it.type == ItemType.TORRENT }
            DownloadFilter.WEB -> state.items.filter { it.type == ItemType.WEBDL }
            DownloadFilter.USENET -> state.items.filter { it.type == ItemType.USENET }
        }
    }

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = { viewModel.refreshAll() },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            strings.downloads,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            "${state.items.count { it.isDownloading }} ${strings.active} · ${state.items.count { it.isCompleted }} ${strings.completed} · ${state.items.count { it.airlocked }} ${strings.airlock}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    PrimaryButton(
                        text = strings.add,
                        onClick = { onShowAddChange(true) },
                        icon = Icons.Filled.Add
                    )
                }
                Spacer(Modifier.height(14.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(
                        listOf(
                            DownloadFilter.ALL to strings.all,
                            DownloadFilter.ACTIVE to strings.active,
                            DownloadFilter.COMPLETED to strings.completed,
                            DownloadFilter.AIRLOCK to strings.airlock
                        )
                    ) { (entry, label) ->
                        val count = when (entry) {
                            DownloadFilter.ALL -> state.items.size
                            DownloadFilter.ACTIVE -> state.items.count { it.isDownloading }
                            DownloadFilter.COMPLETED -> state.items.count { it.isCompleted }
                            else -> state.items.count { it.airlocked }
                        }
                        Chip(label, filter == entry, count) { filter = entry }
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(
                        listOf(
                            DownloadFilter.TORRENTS to strings.torrents,
                            DownloadFilter.WEB to strings.web,
                            DownloadFilter.USENET to strings.usenet
                        )
                    ) { (entry, label) ->
                        val count = state.items.count {
                            when (entry) {
                                DownloadFilter.TORRENTS -> it.type == ItemType.TORRENT
                                DownloadFilter.WEB -> it.type == ItemType.WEBDL
                                else -> it.type == ItemType.USENET
                            }
                        }
                        Chip(label, filter == entry, count) { filter = entry }
                    }
                }
            }

            if (state.queued.isNotEmpty()) {
                item { SectionHeader(strings.queued) }
                items(state.queued, key = { "q${it.id}" }) { queued ->
                    PremiumCard(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.Queue, contentDescription = null,
                                tint = TorboxColors.Warning
                            )
                            Spacer(Modifier.padding(horizontal = 6.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    queued.name ?: "Queued ${queued.type ?: "download"}",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${queued.type ?: ""} · ${relativeTime(queued.createdAt)}",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            IconButton(onClick = { viewModel.controlQueued(queued.id, "start") }) {
                                Icon(
                                    Icons.Filled.PlayArrow, contentDescription = "Start",
                                    tint = TorboxColors.Primary
                                )
                            }
                            IconButton(onClick = { viewModel.controlQueued(queued.id, "delete") }) {
                                Icon(
                                    Icons.Filled.Delete, contentDescription = "Delete queued",
                                    tint = TorboxColors.Danger
                                )
                            }
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Filled.Download,
                        strings.noDownloads,
                        strings.addMagnetLink
                    )
                }
            } else {
                items(filtered.take(visibleCount), key = { it.key }) { item ->
                    ItemCard(item, onClick = { onOpenItem(item) })
                }
                if (filtered.size > visibleCount) {
                    item {
                        com.torbox.manager.ui.GhostButton(
                            "عرض المزيد (${filtered.size - visibleCount})",
                            onClick = { visibleCount += 48 },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(110.dp)) }
        }
    }

    if (showAdd) {
        AddDownloadDialog(
            viewModel = viewModel,
            onDismiss = { onShowAddChange(false) }
        )
    }
}

private enum class AddTab { MAGNET, WEB, USENET }

@Composable
fun AddDownloadDialog(viewModel: AppViewModel, onDismiss: () -> Unit) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    var tab by remember { mutableStateOf(AddTab.MAGNET) }
    var input by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var asQueued by remember { mutableStateOf(false) }
    var onlyCached by remember { mutableStateOf(false) }

    fun readFile(uri: Uri): Pair<String, ByteArray>? {
        val name = runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else null
            }
        }.getOrNull() ?: "upload.bin"
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull() ?: return null
        return name to bytes
    }

    val torrentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            readFile(uri)?.let { (name, bytes) ->
                viewModel.addTorrentFile(name, bytes, asQueued) { onDismiss() }
            } ?: viewModel.showMessage("Could not read that file.")
        }
    }
    val nzbPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            readFile(uri)?.let { (name, bytes) ->
                viewModel.addUsenetFile(name, bytes, asQueued) { onDismiss() }
            } ?: viewModel.showMessage("Could not read that file.")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(26.dp),
        title = { Text(strings.addDownload, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AddTab.entries) { entry ->
                        val label = when (entry) {
                            AddTab.MAGNET -> strings.magnet
                            AddTab.WEB -> strings.webLink
                            AddTab.USENET -> strings.usenet
                        }
                        Chip(label, tab == entry) { tab = entry }
                    }
                }
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = {
                        Text(
                            when (tab) {
                                AddTab.MAGNET -> "Magnet link"
                                AddTab.WEB -> "File / hoster link"
                                AddTab.USENET -> "NZB link"
                            }
                        )
                    },
                    placeholder = {
                        Text(
                            when (tab) {
                                AddTab.MAGNET -> "magnet:?xt=urn:btih:…"
                                AddTab.WEB -> "https://…"
                                AddTab.USENET -> "https://…/file.nzb"
                            }
                        )
                    },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TorboxColors.Primary
                    )
                )
                if (tab != AddTab.MAGNET) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TorboxColors.Primary
                        )
                    )
                }
                Spacer(Modifier.height(8.dp))
                ToggleRow("Add as queued", asQueued) { asQueued = it }
                if (tab != AddTab.USENET) {
                    ToggleRow("Only if already cached", onlyCached) { onlyCached = it }
                }
                Spacer(Modifier.height(10.dp))
                when (tab) {
                    AddTab.MAGNET -> GhostButton(
                        "Upload .torrent file instead",
                        onClick = { torrentPicker.launch(arrayOf("*/*")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    AddTab.USENET -> GhostButton(
                        "Upload .nzb file instead",
                        onClick = { nzbPicker.launch(arrayOf("*/*")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    AddTab.WEB -> Text(
                        "TorBox downloads from supported hosters and direct links.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            PrimaryButton(
                text = strings.addToTorbox,
                enabled = input.isNotBlank(),
                onClick = {
                    val value = input.trim()
                    when (tab) {
                        AddTab.MAGNET -> viewModel.addMagnet(value, asQueued, onlyCached) { onDismiss() }
                        AddTab.WEB -> viewModel.addWebLink(value, password, asQueued, onlyCached) { onDismiss() }
                        AddTab.USENET -> viewModel.addUsenetLink(value, password, asQueued) { onDismiss() }
                    }
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = TorboxColors.Primary,
                checkedTrackColor = TorboxColors.Secondary
            )
        )
    }
}
