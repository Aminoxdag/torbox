package com.torbox.manager.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.torbox.manager.data.api.ItemType
import com.torbox.manager.ui.AnimatedProgress
import com.torbox.manager.ui.AppLanguage
import com.torbox.manager.ui.AppViewModel
import com.torbox.manager.ui.GhostButton
import com.torbox.manager.ui.LocalAppLanguage
import com.torbox.manager.ui.LocalStrings
import com.torbox.manager.ui.PremiumCard
import com.torbox.manager.ui.SectionHeader
import com.torbox.manager.ui.UiState
import com.torbox.manager.ui.theme.TorboxColors
import com.torbox.manager.util.daysUntil
import com.torbox.manager.util.formatBytes
import com.torbox.manager.util.formatDate
import com.torbox.manager.util.formatDateTime
import java.time.Instant
import java.util.Locale

/**
 * Detailed account page. Every value comes from the live TorBox user/stats
 * payloads or the local library state — nothing is estimated or invented.
 */
@Composable
fun AccountScreen(
    state: UiState,
    viewModel: AppViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val strings = LocalStrings.current
    val arabic = LocalAppLanguage.current == AppLanguage.ARABIC
    val user = state.user
    val general = state.stats?.general
    val items = state.items
    val serverEmail by viewModel.serverEmail.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val categories by viewModel.categories.collectAsState()
    var confirmDisconnect by remember { mutableStateOf(false) }

    val email = user?.email ?: user?.baseEmail
    val libraryBytes = items.sumOf { it.size }
    val airlockedItems = items.filter { it.airlocked }
    val airlockedBytes = airlockedItems.sumOf { it.size }
    val airlockLimit = general?.airlockStorageLimit ?: 0L
    val totalDownloaded = general?.totalDownloaded?.takeIf { it > 0 }
        ?: user?.totalBytesDownloaded ?: 0L
    val totalUploaded = general?.totalUploaded?.takeIf { it > 0 }
        ?: user?.totalBytesUploaded ?: 0L
    val ratio = general?.ratio?.takeIf { it > 0 }
        ?: if (totalDownloaded > 0) totalUploaded.toDouble() / totalDownloaded else 0.0
    val daysLeft = daysUntil(user?.premiumExpiresAt)

    fun t(ar: String, en: String) = if (arabic) ar else en
    fun yesNo(value: Boolean) = if (value) strings.yes else strings.no

    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = t("رجوع", "Back")
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    strings.account,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { viewModel.refreshAll() },
                    modifier = Modifier.clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = t("تحديث", "Refresh"))
                }
            }
            Spacer(Modifier.height(18.dp))

            // Identity hero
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
                            Modifier.size(56.dp).clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                (email ?: "T").take(1).uppercase(),
                                color = Color.White,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Black
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                email ?: t("حساب TorBox", "TorBox account"),
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                t(
                                    if (user?.isSubscribed == true) "اشتراك فعّال" else "بدون اشتراك فعّال",
                                    if (user?.isSubscribed == true) "Subscription active"
                                    else "No active subscription"
                                ),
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
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (daysLeft != null && user?.isSubscribed == true) {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            when {
                                daysLeft > 1 -> t(
                                    "باقي $daysLeft يوم على انتهاء البريميوم",
                                    "$daysLeft days of premium remaining"
                                )
                                daysLeft == 1L -> t(
                                    "باقي يوم واحد على انتهاء البريميوم",
                                    "1 day of premium remaining"
                                )
                                daysLeft == 0L -> t(
                                    "البريميوم ينتهي اليوم",
                                    "Premium expires today"
                                )
                                else -> t(
                                    "انتهى البريميوم قبل ${-daysLeft} يوم",
                                    "Premium expired ${-daysLeft} days ago"
                                )
                            },
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }

        item { SectionHeader(t("الاشتراك", "Subscription")) }
        item {
            PremiumCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    InfoRow(t("الإيميل", "Email"), email ?: "—")
                    if (!user?.baseEmail.isNullOrBlank() && user?.baseEmail != email) {
                        InfoRow(t("الإيميل الأساسي", "Base email"), user!!.baseEmail!!)
                    }
                    InfoRow(t("الخطة", "Plan"), user?.planName ?: "—")
                    InfoRow(
                        t("حالة الاشتراك", "Subscription"),
                        t(
                            if (user?.isSubscribed == true) "فعّال" else "غير فعّال",
                            if (user?.isSubscribed == true) "Active" else "Inactive"
                        )
                    )
                    InfoRow(strings.premiumUntil, formatDate(user?.premiumExpiresAt))
                    if (daysLeft != null) {
                        InfoRow(
                            t("الأيام المتبقية", "Days remaining"),
                            if (daysLeft >= 0) daysLeft.toString()
                            else t("منتهي", "Expired")
                        )
                    }
                    InfoRow(t("عضو منذ", "Member since"), formatDate(user?.createdAt))
                    if (!user?.cooldownUntil.isNullOrBlank()) {
                        InfoRow(t("فترة الانتظار حتى", "Cooldown until"), formatDateTime(user!!.cooldownUntil))
                    }
                    if ((user?.additionalConcurrentSlots ?: 0) > 0) {
                        InfoRow(
                            t("خانات تنزيل إضافية", "Extra concurrent slots"),
                            user!!.additionalConcurrentSlots.toString()
                        )
                    }
                    InfoRow(t("تخزين طويل الأمد", "Long-term storage"), yesNo(user?.longTermStorage == true))
                    InfoRow(
                        t("توزيع طويل الأمد", "Long-term seeding"),
                        yesNo(user?.longTermSeeding == true),
                        last = true
                    )
                }
            }
        }

        item { SectionHeader(t("المكتبة والتخزين", "Library & storage")) }
        item {
            PremiumCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    InfoRow(strings.librarySize, formatBytes(libraryBytes))
                    InfoRow(t("عدد العناصر", "Items"), items.size.toString())
                    InfoRow(
                        strings.torrents,
                        items.count { it.type == ItemType.TORRENT }.toString()
                    )
                    InfoRow(strings.web, items.count { it.type == ItemType.WEBDL }.toString())
                    InfoRow(
                        strings.usenet,
                        items.count { it.type == ItemType.USENET }.toString()
                    )
                    InfoRow(strings.favorites, favorites.size.toString())
                    InfoRow(
                        t("تصنيفات محلية", "Local categories"),
                        categories.size.toString()
                    )
                    if (airlockLimit > 0) {
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = null,
                                tint = TorboxColors.Primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "${strings.airlock} · ${airlockedItems.size} ${strings.items}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${formatBytes(airlockedBytes)} / ${formatBytes(airlockLimit)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        AnimatedProgress(
                            (airlockedBytes.toFloat() / airlockLimit.toFloat()).coerceIn(0f, 1f)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            t(
                                "المتبقي ${formatBytes((airlockLimit - airlockedBytes).coerceAtLeast(0))} من مساحة Airlock",
                                "${formatBytes((airlockLimit - airlockedBytes).coerceAtLeast(0))} of Airlock space remaining"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(10.dp))
                    } else {
                        InfoRow(
                            "${strings.airlock} · ${airlockedItems.size} ${strings.items}",
                            formatBytes(airlockedBytes),
                            last = true
                        )
                    }
                }
            }
        }

        item { SectionHeader(t("النشاط", "Activity")) }
        item {
            PremiumCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    InfoRow(strings.active, items.count { it.isDownloading }.toString())
                    InfoRow(strings.completed, items.count { it.isCompleted }.toString())
                    InfoRow(strings.queued, state.queued.size.toString())
                    InfoRow(strings.totalDownloaded, formatBytes(totalDownloaded))
                    InfoRow(strings.totalUploaded, formatBytes(totalUploaded))
                    InfoRow(
                        strings.ratio,
                        String.format(Locale.US, "%.2f", ratio)
                    )
                    if ((general?.totalItemsDownloaded ?: 0) > 0) {
                        InfoRow(
                            t("إجمالي العناصر المنزّلة", "Total items downloaded"),
                            general!!.totalItemsDownloaded.toString()
                        )
                    }
                    if ((user?.torrentsDownloaded ?: 0) > 0) {
                        InfoRow(
                            t("تورنتات منزّلة", "Torrents downloaded"),
                            user!!.torrentsDownloaded.toString()
                        )
                    }
                    if ((user?.webDownloadsDownloaded ?: 0) > 0) {
                        InfoRow(
                            t("تنزيلات ويب منزّلة", "Web downloads downloaded"),
                            user!!.webDownloadsDownloaded.toString()
                        )
                    }
                    if ((user?.usenetDownloadsDownloaded ?: 0) > 0) {
                        InfoRow(
                            t("Usenet منزّلة", "Usenet downloaded"),
                            user!!.usenetDownloadsDownloaded.toString()
                        )
                    }
                    InfoRow(
                        t("تنزيلات Airlock", "Airlocked downloads"),
                        (general?.airlockedDownloads ?: airlockedItems.size.toLong()).toString(),
                        last = true
                    )
                }
            }
        }

        item { SectionHeader(t("الاتصال", "Connection")) }
        item {
            PremiumCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    InfoRow(
                        t("اتصال TorBox API", "TorBox API"),
                        when {
                            state.offlineSnapshot -> t(
                                "نسخة محفوظة — غير متصل الآن",
                                "Offline snapshot — not connected now"
                            )
                            state.connected -> t("متصل", "Connected")
                            else -> t("غير متصل", "Disconnected")
                        }
                    )
                    InfoRow(
                        t("آخر تحديث", "Last updated"),
                        state.lastUpdated?.let { formatDateTime(Instant.ofEpochMilli(it).toString()) }
                            ?: "—"
                    )
                    InfoRow(
                        t("الحساب الخادمي", "Server account"),
                        serverEmail ?: t("غير مربوط", "Not linked"),
                        last = true
                    )
                    if (serverEmail != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            t(
                                "مفتاح TorBox محفوظ مشفّرًا في حسابك الخادمي ويرجع لو حذفت التطبيق.",
                                "Your TorBox key is stored encrypted in your server account and restores after reinstalling."
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }

        item { SectionHeader(t("إجراءات", "Actions")) }
        item {
            PremiumCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    GhostButton(
                        text = strings.settings,
                        onClick = onOpenSettings,
                        icon = Icons.Filled.Settings,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    if (serverEmail != null) {
                        GhostButton(
                            text = t("تسجيل خروج الحساب الخادمي", "Sign out server account"),
                            onClick = { viewModel.serverSignOut() },
                            icon = Icons.Filled.Logout,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        GhostButton(
                            text = t(
                                "ربط حساب خادمي لحفظ المفتاح",
                                "Link a server account to save your key"
                            ),
                            onClick = onOpenSettings,
                            icon = Icons.Filled.Key,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    GhostButton(
                        text = strings.disconnect,
                        onClick = { confirmDisconnect = true },
                        icon = Icons.Filled.Key,
                        danger = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        t(
                            "قطع الاتصال يحذف المفتاح المشفّر من هذا الجهاز فقط. حساب TorBox وتنزيلاتك لا تتأثر.",
                            "Disconnecting removes the encrypted key from this device only. Your TorBox account and downloads are not affected."
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Spacer(Modifier.height(110.dp))
        }
    }

    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            title = { Text(t("قطع الاتصال؟", "Disconnect account?")) },
            text = {
                Text(
                    t(
                        "سيُحذف مفتاح API المشفّر من هذا الجهاز. حساب TorBox وتنزيلاتك لا تتأثر، وتقدر ترجع بنفس المفتاح أو بمفتاح جديد.",
                        "The encrypted API key will be removed from this device. Your TorBox account and downloads are not affected; reconnect any time with the same or a new key."
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDisconnect = false
                    viewModel.disconnect()
                }) { Text(t("قطع الاتصال", "Disconnect")) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDisconnect = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String, last: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(16.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
    if (!last) {
        Box(
            Modifier.fillMaxWidth().height(1.dp)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        )
    }
}
