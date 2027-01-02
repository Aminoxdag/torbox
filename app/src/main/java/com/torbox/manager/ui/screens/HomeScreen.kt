package com.torbox.manager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
    val isArabic = strings.home == "الرئيسية"
    val planName = user?.planName ?: "—"
    val accountEmail = user?.email?.takeIf { it.isNotBlank() }
    // The local part is the only name-like value the API actually provides.
    val accountName = accountEmail?.substringBefore("@")?.takeIf { it.isNotBlank() }
    val greeting = if (isArabic) {
        accountName?.let { "مرحباً، $it" } ?: "مرحباً"
    } else {
        accountName?.let { "Hello, $it" } ?: "Hello"
    }
    val accountStatus = when {
        user == null -> "—"
        user.isSubscribed -> if (isArabic) "نشط" else "Active"
        else -> if (isArabic) "غير نشط" else "Inactive"
    }

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = { viewModel.refreshAll() },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Spacer(Modifier.height(12.dp))
                // In RTL the first child is placed at the right: profile right, controls left.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HomeIconButton(
                        icon = Icons.Filled.Person,
                        contentDescription = if (isArabic) "الحساب" else "Account",
                        onClick = onOpenAccount
                    )
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            greeting,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "TorBox $planName • $accountStatus",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    HomeIconButton(
                        icon = Icons.Filled.Refresh,
                        contentDescription = if (isArabic) "تحديث" else "Refresh",
                        onClick = { viewModel.refreshAll() }
                    )
                    Spacer(Modifier.width(8.dp))
                    HomeIconButton(
                        icon = Icons.Filled.Settings,
                        contentDescription = if (isArabic) "الإعدادات" else "Settings",
                        onClick = onOpenSettings
                    )
                }
            }

            item {
                PremiumCard(
                    modifier = Modifier.fillMaxWidth()
                        .border(1.dp, TorboxColors.Primary.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(48.dp).clip(CircleShape)
                                    .background(TorboxColors.Primary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = TorboxColors.Primary,
                                    modifier = Modifier.size(23.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (isArabic) "حساب TorBox" else "TorBox account",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    accountEmail ?: "—",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (state.offlineSnapshot) {
                                    Text(
                                        strings.offlineSnapshot,
                                        color = TorboxColors.Warning,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                }
                            }
                            StatusPill(user?.isSubscribed == true, accountStatus)
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (isArabic) "الخطة" else "Plan",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(planName, style = MaterialTheme.typography.titleLarge)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    strings.premiumUntil,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    user?.premiumExpiresAt?.let { formatDate(it) } ?: "—",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        daysUntil(user?.premiumExpiresAt)?.let { days ->
                            if (days in 0..3650) {
                                Spacer(Modifier.height(4.dp))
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
                PremiumCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    strings.librarySize,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    formatBytes(libraryBytes),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Text(
                                "${items.size} ${if (isArabic) "عنصر" else "items"}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        if (airlockLimit > 0) {
                            Spacer(Modifier.height(14.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    strings.airlock,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "${formatBytes(airlockedBytes)} / ${formatBytes(airlockLimit)}",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            AnimatedProgress(
                                (airlockedBytes.toFloat() / airlockLimit.toFloat()).coerceIn(0f, 1f)
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            HomeStatCard(strings.active, active.size.toString(), Modifier.weight(1f))
                            HomeStatCard(strings.completed, completed.size.toString(), Modifier.weight(1f))
                            HomeStatCard(strings.queued, state.queued.size.toString(), Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(9.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            HomeStatCard(strings.ratio, state.stats?.general?.ratio?.let { String.format("%.2f", it) } ?: "—", Modifier.weight(1f))
                            HomeStatCard(strings.totalDownloaded, (state.stats?.general?.totalDownloaded ?: user?.totalBytesDownloaded)?.let { formatBytes(it) } ?: "—", Modifier.weight(1f))
                            HomeStatCard(strings.totalUploaded, (state.stats?.general?.totalUploaded ?: user?.totalBytesUploaded)?.let { formatBytes(it) } ?: "—", Modifier.weight(1f))
                        }
                    }
                }
            }

            item {
                SectionHeader(if (isArabic) "إجراءات سريعة" else "Quick actions")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction(strings.add, Icons.Filled.Add, onAdd, Modifier.weight(1f), accent = true)
                    QuickAction(strings.library, Icons.Filled.Inbox, onOpenLibrary, Modifier.weight(1f))
                    QuickAction(strings.activeDownloads, Icons.Filled.Refresh, onOpenDownloads, Modifier.weight(1f))
                }
            }

            if (active.isNotEmpty()) {
                item {
                    SectionHeader("${strings.activeDownloads} · ${active.size}", strings.seeAll) { onOpenDownloads() }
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
                item { EmptyState(Icons.Filled.Inbox, strings.noItems, strings.addMagnetLink) }
            } else {
                items(items.take(9).chunked(3)) { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowItems.forEach { item ->
                            PosterCard(item, onClick = { onOpenItem(item) }, modifier = Modifier.weight(1f))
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
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(38.dp).clip(RoundedCornerShape(11.dp))
                                    .background(TorboxColors.Primary.copy(alpha = 0.13f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Notifications, contentDescription = null, tint = TorboxColors.Primary, modifier = Modifier.size(19.dp))
                            }
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Text(notification.title ?: "TorBox", style = MaterialTheme.typography.titleMedium)
                                notification.message?.let {
                                    Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Text(relativeTime(notification.createdAt), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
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
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit = {}
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Icon(icon, contentDescription = contentDescription, tint = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun HomeStatCard(label: String, value: String, modifier: Modifier = Modifier) {
    PremiumCard(modifier) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 11.dp)) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun StatusPill(active: Boolean, text: String) {
    Box(
        Modifier.clip(RoundedCornerShape(50))
            .background(if (active) TorboxColors.Primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(text, color = if (active) TorboxColors.Primary else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun QuickAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false
) {
    PremiumCard(modifier = modifier.aspectRatio(1f).clickable { onClick() }) {
        Column(
            Modifier.fillMaxSize().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                Modifier.size(48.dp).clip(CircleShape)
                    .background(if (accent) TorboxColors.Primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = if (accent) TorboxColors.Primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
