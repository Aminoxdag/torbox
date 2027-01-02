package com.torbox.manager

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.torbox.manager.data.api.DownloadItem
import com.torbox.manager.ui.AppViewModel
import com.torbox.manager.ui.AppLanguage
import com.torbox.manager.ui.GradientBackground
import com.torbox.manager.ui.LocalAppLanguage
import com.torbox.manager.ui.LocalStrings
import com.torbox.manager.ui.stringsFor
import com.torbox.manager.ui.screens.AccountScreen
import com.torbox.manager.ui.screens.AuthScreen
import com.torbox.manager.ui.screens.DetailScreen
import com.torbox.manager.ui.screens.DownloadsScreen
import com.torbox.manager.ui.screens.HomeScreen
import com.torbox.manager.ui.screens.LibraryScreen
import com.torbox.manager.ui.screens.PlayerScreen
import com.torbox.manager.ui.screens.SearchScreen
import com.torbox.manager.ui.screens.SettingsScreen
import com.torbox.manager.ui.theme.TorboxColors
import com.torbox.manager.ui.theme.TorboxManagerTheme

class MainActivity : ComponentActivity() {

    private var pendingMagnet by mutableStateOf<String?>(null)
    private lateinit var viewModel: AppViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingMagnet = intent?.dataString?.takeIf { it.startsWith("magnet:") }
        val container = (application as TorboxApp).container
        viewModel = androidx.lifecycle.ViewModelProvider(
            this, AppViewModel.factory(container)
        )[AppViewModel::class.java]
        handleAuthCallback(intent)
        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            val language by viewModel.language.collectAsState()
            TorboxManagerTheme(themeMode, language) {
                CompositionLocalProvider(
                    LocalStrings provides stringsFor(language),
                    LocalAppLanguage provides language,
                    LocalLayoutDirection provides
                        if (language == AppLanguage.ARABIC) LayoutDirection.Rtl
                        else LayoutDirection.Ltr
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.onBackground
                    ) {
                        AppRoot(viewModel, pendingMagnet) { pendingMagnet = null }
                    }
                }
            }
        }
    }

    private fun handleAuthCallback(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "torboxmanager") return
        val fragment = data.fragment ?: return
        val params = fragment.split("&").mapNotNull {
            val parts = it.split("=", limit = 2)
            if (parts.size == 2) parts[0] to android.net.Uri.decode(parts[1]) else null
        }.toMap()
        val access = params["access_token"]
        val refresh = params["refresh_token"]
        if (!access.isNullOrBlank() && !refresh.isNullOrBlank()) {
            viewModel.googleCallback(access, refresh)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingMagnet = intent.dataString?.takeIf { it.startsWith("magnet:") }
        handleAuthCallback(intent)
    }
}

private enum class Tab(val route: String, val icon: ImageVector) {
    HOME("home", Icons.Filled.Home),
    LIBRARY("library", Icons.Filled.VideoLibrary),
    DOWNLOADS("downloads", Icons.Filled.Download),
    SEARCH("search", Icons.Filled.Search),
    SETTINGS("settings", Icons.Filled.Settings)
}

@Composable
private fun AppRoot(
    viewModel: AppViewModel,
    pendingMagnet: String?,
    onMagnetConsumed: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var selectedItem by remember { mutableStateOf<DownloadItem?>(null) }
    var playing by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    val detailTransition = remember { MutableTransitionState(false) }
    var showAdd by remember { mutableStateOf(false) }

    // Keep the selected item through the exit animation, then release it.
    LaunchedEffect(detailTransition.currentState, detailTransition.targetState, detailTransition.isIdle) {
        if (detailTransition.isIdle && !detailTransition.currentState && !detailTransition.targetState) {
            selectedItem = null
        }
    }
    LaunchedEffect(state.connected) {
        if (!state.connected) detailTransition.targetState = false
    }

    // Keep the detail screen in sync with refreshed data.
    LaunchedEffect(state.items) {
        selectedItem?.let { current ->
            state.items.firstOrNull { it.key == current.key }?.let { selectedItem = it }
        }
    }

    LaunchedEffect(state.error) {
        state.error?.let {
            // While signed out, AuthScreen shows the error inline (incl.
            // inside the sign-in sheet), so only consume it once connected.
            if (state.connected) {
                snackbar.showSnackbar(it)
                viewModel.consumeError()
            }
        }
    }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }
    LaunchedEffect(pendingMagnet, state.connected) {
        val magnet = pendingMagnet
        if (magnet != null && state.connected) {
            viewModel.addMagnet(magnet, asQueued = false, onlyCached = false) {}
            onMagnetConsumed()
        }
    }

    GradientBackground {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbar) }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when {
                    state.checkingSession -> Splash()
                    !state.connected -> AuthScreen(
                        connecting = state.connecting,
                        error = state.error,
                        onConnect = { viewModel.connect(it) },
                        onServerSignIn = { email, pw -> viewModel.serverSignIn(email, pw) },
                        onServerSignUp = { email, pw, key ->
                            viewModel.serverSignUp(email, pw, key)
                        }
                    )
                    else -> {
                        // Keep the current tab alive beneath the details sheet.
                        MainTabs(
                            viewModel = viewModel,
                            showAdd = showAdd,
                            onShowAddChange = { showAdd = it },
                            onOpenItem = {
                                selectedItem = it
                                detailTransition.targetState = true
                            }
                        )
                        AnimatedVisibility(
                            visible = detailTransition.targetState,
                            enter = fadeIn(tween(300)),
                            exit = fadeOut(tween(240))
                        ) {
                            Box(
                                Modifier.fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .clickable { detailTransition.targetState = false }
                            )
                        }
                        BackHandler(enabled = detailTransition.targetState && playing == null) {
                            detailTransition.targetState = false
                        }
                        AnimatedVisibility(
                            visibleState = detailTransition,
                            modifier = Modifier.align(Alignment.BottomCenter)
                                .fillMaxWidth().fillMaxHeight(0.94f),
                            enter = slideInVertically(
                                animationSpec = tween(500, easing = FastOutSlowInEasing),
                                initialOffsetY = { it }
                            ) + fadeIn(tween(300)),
                            exit = slideOutVertically(
                                animationSpec = tween(300, easing = FastOutSlowInEasing),
                                targetOffsetY = { it }
                            ) + fadeOut(tween(240))
                        ) {
                            Box(
                                Modifier.fillMaxSize()
                                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                                    .background(MaterialTheme.colorScheme.background)
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                                        RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                                    )
                            ) {
                                selectedItem?.let { item ->
                                    DetailScreen(
                                        item = item,
                                        viewModel = viewModel,
                                        onBack = { detailTransition.targetState = false },
                                        onPlay = { url, title, fileName ->
                                            playing = Triple(url, title, fileName)
                                        }
                                    )
                                }
                            }
                        }
                        playing?.let { current ->
                            PlayerScreen(
                                streamUrl = current.first,
                                title = current.second,
                                fileName = current.third,
                                onBack = { playing = null }
                            )
                        }
                    }
                }
                val updateInfo by viewModel.updateInfo.collectAsState()
                val updateProgress by viewModel.updateProgress.collectAsState()
                val language by viewModel.language.collectAsState()
                val arabic = language == AppLanguage.ARABIC
                updateInfo?.let { info ->
                    if (playing == null) {
                        Row(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 16.dp, vertical = 96.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(TorboxColors.Primary)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (arabic) "تحديث متوفر ${info.version}"
                                    else "Update available ${info.version}",
                                    color = Color(0xFF032117),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    when {
                                        updateProgress != null && arabic ->
                                            "جارٍ التنزيل… ${updateProgress}%"
                                        updateProgress != null ->
                                            "Downloading… ${updateProgress}%"
                                        arabic ->
                                            "اضغط تحديث وسيُثبّت فوق نسختك دون فقدان بياناتك"
                                        else ->
                                            "Tap update to install over your version, keeping your data"
                                    },
                                    color = Color(0xFF032117).copy(alpha = 0.75f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            androidx.compose.material3.TextButton(
                                onClick = { viewModel.downloadAndInstallUpdate() },
                                enabled = updateProgress == null
                            ) {
                                Text(
                                    if (arabic) "حدّث" else "Update",
                                    color = Color(0xFF032117),
                                    fontWeight = FontWeight.Black
                                )
                            }
                            androidx.compose.material3.IconButton(
                                onClick = { viewModel.dismissUpdate() }
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = if (arabic) "إغلاق" else "Dismiss",
                                    tint = Color(0xFF032117)
                                )
                            }
                        }
                    }
                }
                if (state.loading && state.connected && selectedItem == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = TorboxColors.Primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun Splash() {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(88.dp).clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF12382B)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "T", color = Color(0xFFE6F4EC),
                style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black
            )
        }
        Spacer(Modifier.height(22.dp))
        Text("Torbox Manager", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(18.dp))
        CircularProgressIndicator(color = TorboxColors.Primary)
    }
}

@Composable
private fun MainTabs(
    viewModel: AppViewModel,
    showAdd: Boolean,
    onShowAddChange: (Boolean) -> Unit,
    onOpenItem: (DownloadItem) -> Unit
) {
    val state by viewModel.state.collectAsState()
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: Tab.HOME.route
    val strings = LocalStrings.current
    var showAccount by remember { mutableStateOf(false) }
    fun tabLabel(tab: Tab): String = when (tab) {
        Tab.HOME -> strings.home
        Tab.LIBRARY -> strings.library
        Tab.DOWNLOADS -> strings.downloads
        Tab.SEARCH -> strings.search
        Tab.SETTINGS -> strings.settings
    }

    fun go(tab: Tab) {
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BackHandler(enabled = currentRoute != Tab.HOME.route) { go(Tab.HOME) }

    Box(Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = Tab.HOME.route,
            modifier = Modifier.fillMaxSize()
        ) {
            composable(Tab.HOME.route) {
                HomeScreen(
                    state = state,
                    viewModel = viewModel,
                    onOpenItem = onOpenItem,
                    onAdd = {
                        go(Tab.DOWNLOADS)
                        onShowAddChange(true)
                    },
                    onOpenLibrary = { go(Tab.LIBRARY) },
                    onOpenDownloads = { go(Tab.DOWNLOADS) },
                    onOpenSettings = { go(Tab.SETTINGS) },
                    onOpenAccount = { showAccount = true }
                )
            }
            composable(Tab.LIBRARY.route) { LibraryScreen(state, viewModel, onOpenItem) }
            composable(Tab.DOWNLOADS.route) {
                DownloadsScreen(state, viewModel, showAdd, onShowAddChange, onOpenItem)
            }
            composable(Tab.SEARCH.route) { SearchScreen(state, viewModel, onOpenItem) }
            composable(Tab.SETTINGS.route) { SettingsScreen(state, viewModel) }
        }

        // Floating, curved, semi-transparent pill nav; content scrolls behind it.
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.80f))
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                    RoundedCornerShape(32.dp)
                )
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Tab.entries.forEach { tab ->
                val selected = currentRoute == tab.route
                Column(
                    Modifier.weight(1f)
                        .clickable { go(tab) }
                        .heightIn(min = 48.dp)
                        .padding(vertical = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 48.dp, height = 28.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) Color(0xFF123D2E) else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            tab.icon,
                            contentDescription = tabLabel(tab),
                            tint = if (selected) TorboxColors.Primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        val activeCount = state.items.count { it.isDownloading }
                        if (tab == Tab.DOWNLOADS && activeCount > 0) {
                            Box(
                                Modifier.align(Alignment.TopEnd)
                                    .clip(CircleShape)
                                    .background(Color(0xFF124333))
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    activeCount.toString(),
                                    color = Color(0xFFE6F4EC),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        tabLabel(tab),
                        color = if (selected) TorboxColors.Primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
            }
        }
 
        // Account page: full-screen overlay above the tabs.
        if (showAccount) {
            BackHandler { showAccount = false }
            AccountScreen(
                state = state,
                viewModel = viewModel,
                onBack = { showAccount = false },
                onOpenSettings = {
                    showAccount = false
                    go(Tab.SETTINGS)
                }
            )
        }
    }
}
