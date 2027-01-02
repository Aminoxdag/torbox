package com.torbox.manager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.torbox.manager.data.api.DownloadItem
import com.torbox.manager.ui.AnimatedProgress
import com.torbox.manager.ui.AppViewModel
import com.torbox.manager.ui.DownloadRow
import com.torbox.manager.ui.EmptyState
import com.torbox.manager.ui.LocalStrings
import com.torbox.manager.ui.PosterCard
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
    onOpenDownloads: () -> Unit
) {
    val strings = LocalStrings.current
    val user = state.user
    val items = state.items
    val active = items.filter { it.isDownloading }
    val completed = items.filter { it.isCompleted }
    val libraryBytes = items.sumOf { it.size }
    val airlockedBytes = items.filter { it.airlocked }.sumOf { it.size }
    val airlockLimit = state.stats?.general?.airlockStorageLimit ?: 0L
    val isArabic = strings.home == "الرئيسية"
    val planName = user?.planName ?: "—"
    val accountEmail = user?.email ?: "—"

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = { viewModel.refreshAll() },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (isArabic) "لوحة التحكم" else "Dashboard",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            if (state.offlineSnapshot) strings.offlineSnapshot
                            else if (isArabic) "كل ما يخص مكتبتك في مكان واحد"
                            else "Everything in your library, at a glance",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    HomeIconButton(
                        icon = Icons.Filled.Add,
                        contentDescription = strings.add,
                        onClick = onAdd,
                        accent = true
                    )
                    Spacer(Modifier.width(8.dp))
                    HomeIconButton(
                        icon = Icons.Filled.Refresh,
                        contentDescription = if (isArabic) "تحديث" else "Refresh",
                        onClick = { viewModel.refreshAll() }
                    )
                }
            }

            item {
                PremiumCard(
                    modifier = Modifier.fillMaxWidth()
                        .border(1.dp, TorboxColors.Primary.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(46.dp).clip(CircleShape)
                                    .background(TorboxColors.Primary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    accountEmail.firstOrNull()?.uppercase() ?: "—",
                                    color = TorboxColors.Primary,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Black
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    accountEmail,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1
                                )
                                Text(
                                    planName,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            StatusPill(
                                active = user?.isSubscribed == true,
                                text = if (user?.isSubscribed == true) {
                                    if (isArabic) "نشط" else "Active"
                                } else {
                                    if (isArabic) "غير نشط" else "Inactive"
                                }
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            strings.premiumUntil,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall
                        )
                        Text(
                            user?.premiumExpiresAt?.let { formatDate(it) } ?: "—",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        daysUntil(user?.premiumExpiresAt)?.let { days ->
                            if (days in 0..3650) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    if (isArabic) "$days يوم متبقٍ" else "$days days remaining",
                                    color = TorboxColors.Primary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(if (isArabic) "التخزين والإحصاءات" else "Storage & stats")
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HomeStatCard(strings.librarySize, formatBytes(libraryBytes), Modifier.weight(1f))
                        HomeStatCard(strings.items, items.size.toString(), Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HomeStatCard(strings.active, active.size.toString(), Modifier.weight(1f))
                        HomeStatCard(strings.completed, completed.size.toString(), Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HomeStatCard(strings.queued, state.queued.size.toString(), Modifier.weight(1f))
                        HomeStatCard(
                            strings.ratio,
                            String.format("%.2f", state.stats?.general?.ratio ?: 0.0),
                            Modifier.weight(1f)
                        )
                    }
                    if (airlockLimit > 0) {
                        PremiumCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(15.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        strings.airlock,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        "${formatBytes(airlockedBytes)} / ${formatBytes(airlockLimit)}",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Spacer(Modifier.height(9.dp))
                                AnimatedProgress(
                                    (airlockedBytes.toFloat() / airlockLimit.toFloat()).coerceIn(0f, 1f)
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(if (isArabic) "إجراءات سريعة" else "Quick actions")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction(
                        label = strings.add,
                        icon = Icons.Filled.Add,
                        onClick = onAdd,
                        modifier = Modifier.weight(1f),
                        accent = true
                    )
                    QuickAction(
                        label = strings.library,
                        icon = Icons.Filled.Inbox,
                        onClick = onOpenLibrary,
                        modifier = Modifier.weight(1f)
                    )
                    QuickAction(
                        label = strings.activeDownloads,
                        icon = Icons.Filled.Refresh,
                        onClick = onOpenDownloads,
                        modifier = Modifier.weight(1f)
                    )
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
                            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    EmptyState(Icons.Filled.Inbox, strings.noItems, strings.addMagnetLink)
                }
            } else {
                items(items.take(9).chunked(3)) { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(38.dp).clip(RoundedCornerShape(11.dp))
                                    .background(TorboxColors.Primary.copy(alpha = 0.13f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.Notifications,
                                    contentDescription = null,
                                    tint = TorboxColors.Primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(Modifier.width(11.dp))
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
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(96.dp)) }
        }
    }
}

@Composable
private fun HomeIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    accent: Boolean = false
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp).clip(CircleShape).background(
            if (accent) TorboxColors.Primary.copy(alpha = 0.17f)
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (accent) TorboxColors.Primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun HomeStatCard(label: String, value: String, modifier: Modifier = Modifier) {
    PremiumCard(modifier) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 13.dp)) {
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StatusPill(active: Boolean, text: String) {
    Box(
        Modifier.clip(RoundedCornerShape(50))
            .background(
                if (active) TorboxColors.Primary.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text,
            color = if (active) TorboxColors.Primary else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun QuickAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false
) {
    PremiumCard(
        modifier = modifier.clickable { onClick() }
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (accent) TorboxColors.Primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
        }
    }
}
