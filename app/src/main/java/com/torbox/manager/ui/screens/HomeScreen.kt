package com.torbox.manager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.torbox.manager.data.api.DownloadItem
import com.torbox.manager.ui.AnimatedProgress
import com.torbox.manager.ui.AppViewModel
import com.torbox.manager.ui.EmptyState
import com.torbox.manager.ui.DownloadRow
import com.torbox.manager.ui.PosterCard
import com.torbox.manager.ui.LocalStrings
import com.torbox.manager.ui.PremiumCard
import com.torbox.manager.ui.SectionHeader
import com.torbox.manager.ui.UiState
import com.torbox.manager.ui.theme.TorboxColors
import com.torbox.manager.util.daysUntil
import com.torbox.manager.util.formatBytes
import com.torbox.manager.util.formatDate
import com.torbox.manager.util.relativeTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: UiState,
    viewModel: AppViewModel,
    onOpenItem: (DownloadItem) -> Unit,
    onAdd: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenAccount: () -> Unit = {}
) {
    val strings = LocalStrings.current
    val user = state.user
    val items = state.items
    val active = items.filter { it.isDownloading }
    val completed = items.filter { it.isCompleted }
    val libraryBytes = items.sumOf { it.size }
    val airlockedBytes = items.filter { it.airlocked }.sumOf { it.size }
    val airlockLimit = state.stats?.general?.airlockStorageLimit ?: 0L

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
                    Box(
                        Modifier.size(48.dp).clip(CircleShape)
                            .background(TorboxColors.Primary.copy(alpha = 0.18f))
                            .clickable { onOpenAccount() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            (user?.email ?: "T").take(1).uppercase(),
                            color = TorboxColors.Primary,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (strings.home == "الرئيسية") "مرحبًا" else "Hello",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            if (state.offlineSnapshot) strings.offlineSnapshot
                            else if (strings.home == "الرئيسية") "مكتبتك السحابية جاهزة"
                            else "Your cloud library is ready",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    IconButton(
                        onClick = { onAdd() },
                        modifier = Modifier.clip(CircleShape)
                            .background(TorboxColors.Primary.copy(alpha = 0.18f))
                    ) {
                        Icon(
                            Icons.Filled.Add, contentDescription = strings.add,
                            tint = TorboxColors.Primary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = { viewModel.refreshAll() },
                        modifier = Modifier.clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                    }
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = { onOpenSettings() },
                        modifier = Modifier.clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = strings.settings)
                    }
                }
                Spacer(Modifier.height(18.dp))

                // Account hero card
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF0B120E), Color(0xFF0E241A), Color(0xFF0B120E))
                            )
                        )
                        .padding(22.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(46.dp).clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    (user?.email ?: "T").take(1).uppercase(),
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Black
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    user?.email ?: "TorBox account",
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1
                                )
                                Text(
                                    "${user?.planName ?: "—"} plan" +
                                        if (user?.isSubscribed == true) " · Active" else "",
                                    color = Color.White.copy(alpha = 0.75f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Box(
                                Modifier.clip(RoundedCornerShape(50))
                                    .background(TorboxColors.Primary)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    user?.planName?.uppercase() ?: "—",
                                    color = Color(0xFF032117),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        Row {
                            HeroStat(strings.librarySize, formatBytes(libraryBytes), Modifier.weight(1f))
                            HeroStat(strings.items, items.size.toString(), Modifier.weight(1f))
                            HeroStat(
                                strings.premiumUntil,
                                user?.premiumExpiresAt?.let { formatDate(it) } ?: "—",
                                Modifier.weight(1.2f)
                            )
                        }
                        daysUntil(user?.premiumExpiresAt)?.let { days ->
                            if (days in 0..3650) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    if (days == 0L) "Premium expires today"
                                    else "$days days of premium remaining",
                                    color = Color.White.copy(alpha = 0.8f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row {
                            HeroStat(strings.active, active.size.toString(), Modifier.weight(1f))
                            HeroStat(strings.completed, completed.size.toString(), Modifier.weight(1f))
                            HeroStat(strings.queued, state.queued.size.toString(), Modifier.weight(1f))
                            HeroStat(
                                strings.ratio,
                                String.format("%.2f", state.stats?.general?.ratio ?: 0.0),
                                Modifier.weight(1f)
                            )
                        }
                        if (airlockLimit > 0) {
                            Spacer(Modifier.height(16.dp))
                            Row {
                                Text(
                                    strings.airlock,
                                    color = Color.White.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "${formatBytes(airlockedBytes)} / ${formatBytes(airlockLimit)}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Spacer(Modifier.height(7.dp))
                            AnimatedProgress(
                                (airlockedBytes.toFloat() / airlockLimit.toFloat()).coerceIn(0f, 1f)
                            )
                        }
                    }
                }
            }

            if (active.isNotEmpty()) {
                item {
                    SectionHeader(
                        "${strings.activeDownloads} · ${active.size}",
                        strings.seeAll
                    ) { onOpenDownloads() }
                    PremiumCard(Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            active.take(4).forEach { item ->
                                DownloadRow(item, onClick = { onOpenItem(item) })
                            }
                        }
                    }
                }
            }

            item { SectionHeader(strings.recentlyAdded, strings.library) { onOpenLibrary() } }
            if (items.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Filled.Inbox,
                        strings.noItems,
                        strings.addMagnetLink
                    )
                }
            } else {
                items(items.take(9).chunked(3)) { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        rowItems.forEach { item ->
                            PosterCard(
                                item,
                                onClick = { onOpenItem(item) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            if (state.notifications.isNotEmpty()) {
                item {
                    SectionHeader(strings.recentActivity, strings.clear) { viewModel.clearNotifications() }
                }
                items(state.notifications.take(6), key = { it.id }) { notification ->
                    PremiumCard(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                                    .background(TorboxColors.Primary.copy(alpha = 0.13f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.Notifications, contentDescription = null,
                                    tint = TorboxColors.Primary, modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    notification.title ?: "TorBox",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                notification.message?.let {
                                    Text(
                                        it,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            Text(
                                relativeTime(notification.createdAt),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(110.dp)) }
        }
    }
}

@Composable
private fun HeroStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            value, color = Color.White,
            style = MaterialTheme.typography.titleLarge, maxLines = 1
        )
        Text(
            label, color = Color.White.copy(alpha = 0.7f),
            style = MaterialTheme.typography.bodySmall
        )
    }
}

