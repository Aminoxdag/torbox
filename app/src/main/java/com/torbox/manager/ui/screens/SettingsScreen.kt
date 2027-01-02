package com.torbox.manager.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.shape.RoundedCornerShape
import com.torbox.manager.ui.PrimaryButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.torbox.manager.data.UpdateChecker
import com.torbox.manager.data.local.PlayerMode
import com.torbox.manager.data.local.ThemeMode
import com.torbox.manager.ui.AppLanguage
import com.torbox.manager.ui.LocalStrings
import com.torbox.manager.ui.AppViewModel
import com.torbox.manager.ui.Chip
import com.torbox.manager.ui.GhostButton
import com.torbox.manager.ui.PremiumCard
import com.torbox.manager.ui.SectionHeader
import com.torbox.manager.ui.UiState
import com.torbox.manager.util.formatDate

@Composable
fun SettingsScreen(state: UiState, viewModel: AppViewModel) {
    val strings = LocalStrings.current
    val language by viewModel.language.collectAsState()
    val serverEmail by viewModel.serverEmail.collectAsState()
    val playerMode by viewModel.playerMode.collectAsState()
    val arabic = language == AppLanguage.ARABIC
    var linkEmail by remember { mutableStateOf("") }
    var linkPassword by remember { mutableStateOf("") }
    val refreshSeconds by viewModel.refreshSeconds.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsState()
    val updateInfo by viewModel.updateInfo.collectAsState()
    val updateProgress by viewModel.updateProgress.collectAsState()
    val checkingUpdate by viewModel.checkingUpdate.collectAsState()
    val currentVersion = UpdateChecker.currentVersion(LocalContext.current)
    var confirmDisconnect by remember { mutableStateOf(false) }
    var confirmClearCache by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(18.dp))
            Text(
                strings.settings,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black
            )
            Spacer(Modifier.height(16.dp))
            PremiumCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Text(
                        state.user?.email ?: "TorBox account",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${state.user?.planName ?: "—"} plan" +
                            (state.user?.premiumExpiresAt?.let {
                                " · premium until ${formatDate(it)}"
                            } ?: ""),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Connected · API key encrypted with Android Keystore on this device",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        item { SectionHeader(strings.appearance) }
        item {
            PremiumCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Text(strings.theme, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(
                            listOf(
                                ThemeMode.DARK to if (arabic) "زمردي" else "Emerald",
                                ThemeMode.AMOLED to "AMOLED",
                                ThemeMode.ULTRA_AMOLED to
                                    if (arabic) "ألترا أموليد" else "Ultra AMOLED",
                                ThemeMode.LIQUID_GLASS to
                                    if (arabic) "زجاج سائل" else "Liquid Glass",
                                ThemeMode.LIGHT to if (arabic) "فاتح" else "Light"
                            )
                        ) { (mode, label) ->
                            Chip(label, themeMode == mode) { viewModel.setThemeMode(mode) }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(strings.language, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(
                            listOf(
                                AppLanguage.ARABIC to "العربية",
                                AppLanguage.ENGLISH to "English"
                            )
                        ) { (lang, label) ->
                            Chip(label, language == lang) { viewModel.setLanguage(lang) }
                        }
                    }
                }
            }
        }

        item { SectionHeader(if (arabic) "المشغّل" else "Player") }
        item {
            PremiumCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Text(
                        if (arabic)
                            "عند الضغط على تشغيل: اسألني كل مرة، أو شغّل داخل التطبيق، أو افتح دائمًا مشغّلًا خارجيًا تختاره (QuantumMPV أو VLC مثلًا) بالرابط المباشر."
                        else
                            "When you press Play: ask every time, play in app, or always open an external player you choose with the direct link.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(14.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(
                            listOf(
                                PlayerMode.ASK to if (arabic) "اسألني" else "Ask me",
                                PlayerMode.EXTERNAL to if (arabic) "مشغّل خارجي" else "External",
                                PlayerMode.INTERNAL to if (arabic) "داخل التطبيق" else "In app"
                            )
                        ) { (mode, label) ->
                            Chip(label, playerMode == mode) { viewModel.setPlayerMode(mode) }
                        }
                    }
                }
            }
        }
        item { SectionHeader(strings.downloads) }
        item {
            PremiumCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Text(strings.refresh, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Progress, speed and ETA update automatically at this interval.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(0 to "Off", 15 to "15s", 30 to "30s", 60 to "60s")) { (seconds, label) ->
                            Chip(label, refreshSeconds == seconds) {
                                viewModel.setRefreshSeconds(seconds)
                            }
                        }
                    }
                }
            }
        }

        item { SectionHeader(strings.notifications) }
        item {
            PremiumCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    ToggleRow("TorBox notification feed", notificationsEnabled) {
                        viewModel.setNotificationsEnabled(it)
                    }
                    Spacer(Modifier.height(8.dp))
                    GhostButton(
                        "Send test notification",
                        onClick = { viewModel.testNotification() },
                        icon = Icons.Filled.Notifications,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item { SectionHeader(strings.storage) }
        item {
            PremiumCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Text(
                        "Local cache keeps an offline snapshot of your library, " +
                            "plus favorites and categories. Clearing it does not touch your TorBox account.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(14.dp))
                    GhostButton(
                        "Clear local cache",
                        onClick = { confirmClearCache = true },
                        icon = Icons.Filled.CleaningServices,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item { SectionHeader(strings.account) }
        item {
            PremiumCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    GhostButton(
                        strings.disconnect,
                        onClick = { confirmDisconnect = true },
                        icon = Icons.Filled.Logout,
                        danger = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row {
                        Text(
                            "Disconnecting removes the encrypted key from this device. " +
                                "Reconnect any time with the same or a new key.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        item { SectionHeader(if (arabic) "الحساب الخادمي" else "Server account") }
        item {
            PremiumCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    if (serverEmail != null) {
                        Text(
                            if (arabic) "مربوط: $serverEmail" else "Linked: $serverEmail",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (arabic)
                                "مفتاح TorBox محفوظ مشفّرًا في حسابك. لو حذفت التطبيق ورجعت، سجّل دخولك ويرجع كل شيء."
                            else
                                "Your TorBox key is stored encrypted in your account. Reinstall anytime and sign in to restore it.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(14.dp))
                        GhostButton(
                            if (arabic) "تسجيل خروج الحساب الخادمي" else "Sign out server account",
                            onClick = { viewModel.serverSignOut() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            if (arabic)
                                "اربط مفتاحك بحساب خادمي (نفس حساب مواقعك) عشان يرجع تلقائيًا لو حذفت التطبيق أو غيّرت جوالك."
                            else
                                "Link your key to a server account (same as your websites) so it restores automatically after reinstalling.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(14.dp))
                        OutlinedTextField(
                            value = linkEmail,
                            onValueChange = { linkEmail = it },
                            label = { Text(if (arabic) "الإيميل" else "Email") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = linkPassword,
                            onValueChange = { linkPassword = it },
                            label = { Text(if (arabic) "كلمة المرور" else "Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        )
                        Spacer(Modifier.height(14.dp))
                        PrimaryButton(
                            text = if (arabic) "ربط الحساب وحفظ المفتاح" else "Link account & save key",
                            onClick = {
                                viewModel.linkServerAccount(linkEmail, linkPassword, false)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = linkEmail.isNotBlank() && linkPassword.isNotBlank()
                        )
                        Spacer(Modifier.height(10.dp))
                        GhostButton(
                            if (arabic) "إنشاء حساب خادمي جديد وربطه" else "Create server account & link",
                            onClick = {
                                viewModel.linkServerAccount(linkEmail, linkPassword, true)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
        item { SectionHeader(if (arabic) "التحديثات" else "Updates") }
        item {
            PremiumCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Text(
                        if (updateInfo != null)
                            (if (arabic) "تحديث متوفر: " else "Update available: ") +
                                updateInfo!!.version
                        else if (arabic) "التطبيق يفحص التحديثات تلقائيًا عند الفتح"
                        else "The app checks for updates automatically on launch",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        (if (arabic) "النسخة الحالية: " else "Current version: ") +
                            currentVersion + " · " +
                            (if (arabic)
                                "عند صدور نسخة جديدة يظهر شريط تحديث داخل التطبيق، تضغطه فينزّل ويُثبّت فوق نسختك دون فقدان مفتاحك أو بياناتك."
                            else
                                "When a new version is released, an update banner appears in the app; tap it to download and install over your version, keeping your key and data."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(14.dp))
                    if (updateInfo != null) {
                        PrimaryButton(
                            text = if (updateProgress != null)
                                (if (arabic) "جارٍ التنزيل… " else "Downloading… ") +
                                    "${updateProgress}%"
                            else if (arabic) "تنزيل وتثبيت التحديث"
                            else "Download & install update",
                            onClick = { viewModel.downloadAndInstallUpdate() },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = updateProgress == null
                        )
                    } else {
                        GhostButton(
                            if (checkingUpdate)
                                if (arabic) "جارٍ الفحص…" else "Checking…"
                            else if (arabic) "فحص التحديثات الآن" else "Check for updates",
                            onClick = { viewModel.checkForUpdate(manual = true) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
        item { SectionHeader(strings.about) }
        item {
            PremiumCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Text("Torbox Manager $currentVersion", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Native Android app (Kotlin + Jetpack Compose) using the official " +
                            "TorBox API at api.torbox.app. TorBox has no pause operation and no " +
                            "poster/watchlist API; favorites and categories are local, and missing " +
                            "poster images use a neutral icon rather than generated artwork. " +
                            "Download links from TorBox expire after a few hours.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    Row {
                        androidx.compose.material3.Icon(
                            Icons.Filled.Key, contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.padding(horizontal = 5.dp))
                        Text(
                            "Your API key is never logged or uploaded anywhere except TorBox.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            Spacer(Modifier.height(110.dp))
        }
    }

    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            title = { Text("Disconnect account?") },
            text = {
                Text(
                    "The encrypted API key will be removed from this device. " +
                        "Your TorBox account and downloads are not affected."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDisconnect = false
                    viewModel.disconnect()
                }) { Text("Disconnect") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDisconnect = false }) { Text("Cancel") }
            }
        )
    }
    if (confirmClearCache) {
        AlertDialog(
            onDismissRequest = { confirmClearCache = false },
            title = { Text("Clear local cache?") },
            text = { Text("The offline library snapshot will be deleted. Favorites and categories stay.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearCache = false
                    viewModel.clearCache()
                }) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearCache = false }) { Text("Cancel") }
            }
        )
    }
}
