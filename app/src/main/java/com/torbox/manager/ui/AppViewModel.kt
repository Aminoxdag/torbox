package com.torbox.manager.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.torbox.manager.data.ApiResult
import com.torbox.manager.data.SupabaseVault
import com.torbox.manager.data.UpdateChecker
import com.torbox.manager.data.UpdateInfo
import com.torbox.manager.data.api.DownloadItem
import com.torbox.manager.data.api.QueuedItem
import com.torbox.manager.data.api.TorboxNotification
import com.torbox.manager.data.api.UserData
import com.torbox.manager.data.api.UserStats
import com.torbox.manager.data.local.CategoryEntity
import com.torbox.manager.data.local.FavoriteEntity
import com.torbox.manager.data.local.ItemCategoryEntity
import com.torbox.manager.data.local.PlayerMode
import com.torbox.manager.data.local.ThemeMode
import com.torbox.manager.di.AppContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UiState(
    val checkingSession: Boolean = true,
    val connected: Boolean = false,
    val connecting: Boolean = false,
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val user: UserData? = null,
    val stats: UserStats? = null,
    val items: List<DownloadItem> = emptyList(),
    val queued: List<QueuedItem> = emptyList(),
    val notifications: List<TorboxNotification> = emptyList(),
    val searchResults: List<DownloadItem>? = null,
    val searching: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val offlineSnapshot: Boolean = false,
    val lastUpdated: Long? = null
)

class AppViewModel(private val container: AppContainer) : ViewModel() {

    private val repository = container.repository
    private val store = container.secureStore
    private val dao = container.dao

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    val favorites: StateFlow<List<FavoriteEntity>> =
        dao.favorites().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val categories: StateFlow<List<CategoryEntity>> =
        dao.categories().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val itemCategories: StateFlow<List<ItemCategoryEntity>> =
        dao.itemCategories().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val refreshSeconds: StateFlow<Int> =
        store.refreshSeconds.stateIn(viewModelScope, SharingStarted.Eagerly, 30)
    val themeMode: StateFlow<ThemeMode> =
        store.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.DARK)
    val playerMode: StateFlow<PlayerMode> =
        store.playerMode.stateIn(viewModelScope, SharingStarted.Eagerly, PlayerMode.ASK)

    val language: StateFlow<AppLanguage> = store.language
        .map { code -> if (code == "en") AppLanguage.ENGLISH else AppLanguage.ARABIC }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppLanguage.ARABIC)
    val notificationsEnabled: StateFlow<Boolean> =
        store.notificationsEnabled.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    private var autoRefreshJob: Job? = null

    private val _updateInfo = MutableStateFlow<UpdateInfo?>(null)
    val updateInfo: StateFlow<UpdateInfo?> = _updateInfo.asStateFlow()
    private val _updateProgress = MutableStateFlow<Int?>(null)
    val updateProgress: StateFlow<Int?> = _updateProgress.asStateFlow()
    private val _checkingUpdate = MutableStateFlow(false)
    val checkingUpdate: StateFlow<Boolean> = _checkingUpdate.asStateFlow()

    fun checkForUpdate(manual: Boolean = false) {
        if (_checkingUpdate.value) return
        _checkingUpdate.value = true
        viewModelScope.launch {
            val info = UpdateChecker.check(container.context)
            _checkingUpdate.value = false
            _updateInfo.value = info
            if (manual && info == null) {
                showMessage("أنت على أحدث نسخة ✓")
            }
        }
    }

    fun dismissUpdate() {
        _updateInfo.value = null
    }

    fun downloadAndInstallUpdate() {
        val info = _updateInfo.value ?: return
        if (!UpdateChecker.canInstall(container.context)) {
            showMessage("فعّل السماح بتثبيت التطبيقات من Torbox Manager ثم اضغط تحديث مرة ثانية")
            UpdateChecker.requestInstallPermission(container.context)
            return
        }
        if (_updateProgress.value != null) return
        _updateProgress.value = 0
        viewModelScope.launch {
            val apk = UpdateChecker.download(container.context, info) { progress ->
                _updateProgress.value = progress
            }
            _updateProgress.value = null
            if (apk != null) {
                runCatching { UpdateChecker.install(container.context, apk) }
                    .onFailure { showMessage("تعذّر فتح المثبّت") }
            } else {
                showMessage("تعذّر تنزيل التحديث، تحقق من الاتصال")
            }
        }
    }

    init {
        checkForUpdate()
        viewModelScope.launch {
            val saved = store.apiKey()
            if (saved.isNullOrBlank()) {
                _state.update { it.copy(checkingSession = false) }
            } else {
                container.apiKey = saved
                when (val result = repository.validateKey()) {
                    is ApiResult.Success -> {
                        _state.update {
                            it.copy(checkingSession = false, connected = true, user = result.data)
                        }
                        refreshAll(initial = true)
                        startAutoRefresh()
                        viewModelScope.launch { syncFavorites() }
                    }
                    is ApiResult.Failure -> {
                        // Keep the saved key on network/server errors; only an
                        // explicit 401 means it is really invalid.
                        if (result.code == 401) {
                            container.apiKey = null
                            store.clearApiKey()
                            _state.update {
                                it.copy(
                                    checkingSession = false,
                                    error = "Your saved API key was rejected. Please reconnect."
                                )
                            }
                        } else {
                            val cached = repository.cachedItems()
                            _state.update {
                                it.copy(
                                    checkingSession = false, connected = true,
                                    items = cached, offlineSnapshot = cached.isNotEmpty(),
                                    error = result.message
                                )
                            }
                            startAutoRefresh()
                        }
                    }
                }
            }
        }
    }

    fun connect(apiKey: String) {
        val key = apiKey.trim()
        if (key.isBlank()) {
            _state.update { it.copy(error = "Paste your TorBox API key first.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(connecting = true, error = null) }
            container.apiKey = key
            when (val result = repository.validateKey()) {
                is ApiResult.Success -> {
                    store.saveApiKey(key)
                    _state.update {
                        it.copy(connecting = false, connected = true, user = result.data)
                    }
                    refreshAll(initial = true)
                    startAutoRefresh()
                }
                is ApiResult.Failure -> {
                    container.apiKey = null
                    _state.update { it.copy(connecting = false, error = result.message) }
                }
            }
        }
    }

    val serverEmail: StateFlow<String?> =
        store.serverEmail.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private fun serverError(message: String) {
        _state.update { it.copy(connecting = false, error = message) }
    }

    /** Sign in to the server account and restore the TorBox key from its vault. */
    fun serverSignIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            serverError("اكتب الإيميل وكلمة المرور."); return
        }
        viewModelScope.launch {
            _state.update { it.copy(connecting = true, error = null) }
            when (val session = SupabaseVault.signIn(email.trim(), password)) {
                is SupabaseVault.Result.Err -> serverError(session.message)
                is SupabaseVault.Result.Ok -> restoreFromVault(session.value, password)
            }
        }
    }

    /** Create a server account and link the given TorBox key to it. */
    fun serverSignUp(email: String, password: String, apiKey: String) {
        if (email.isBlank() || password.length < 8) {
            serverError("اكتب الإيميل وكلمة مرور من 8 أحرف على الأقل."); return
        }
        if (apiKey.isBlank()) {
            serverError("الصق مفتاح TorBox API لربطه بالحساب."); return
        }
        viewModelScope.launch {
            _state.update { it.copy(connecting = true, error = null) }
            when (val session = SupabaseVault.signUp(email.trim(), password)) {
                is SupabaseVault.Result.Err -> serverError(session.message)
                is SupabaseVault.Result.Ok -> {
                    val value = session.value
                    if (value == null) {
                        serverError("تم إنشاء الحساب. أكّد إيميلك من رسالة التأكيد ثم سجّل الدخول.")
                    } else {
                        uploadVaultAndConnect(value, password, apiKey.trim())
                    }
                }
            }
        }
    }

    /** Link the currently connected TorBox key to a server account. */
    fun linkServerAccount(email: String, password: String, createAccount: Boolean) {
        val key = container.apiKey
        if (key.isNullOrBlank()) {
            serverError("اربط مفتاح TorBox أولًا."); return
        }
        if (createAccount) serverSignUp(email, password, key)
        else viewModelScope.launch {
            _state.update { it.copy(connecting = true, error = null) }
            when (val session = SupabaseVault.signIn(email.trim(), password)) {
                is SupabaseVault.Result.Err -> serverError(session.message)
                is SupabaseVault.Result.Ok ->
                    uploadVaultAndConnect(session.value, password, key)
            }
        }
    }

    /** Google OAuth callback (deep link): restore or link automatically. */
    fun googleCallback(accessToken: String, refreshToken: String) {
        viewModelScope.launch {
            _state.update { it.copy(connecting = true, error = null) }
            when (val user = SupabaseVault.userFromAccessToken(accessToken)) {
                is SupabaseVault.Result.Err -> serverError(user.message)
                is SupabaseVault.Result.Ok -> {
                    val session = user.value.copy(refreshToken = refreshToken)
                    store.saveServerSession(session.email, refreshToken)
                    when (val vault = SupabaseVault.fetchVault(session)) {
                        is SupabaseVault.Result.Err -> serverError(vault.message)
                        is SupabaseVault.Result.Ok -> {
                            val existing = vault.value
                            val currentKey = container.apiKey
                            when {
                                existing != null && SupabaseVault.isGoogleVault(existing) -> {
                                    try {
                                        val key = SupabaseVault.decryptGoogleVault(
                                            session.userId, existing
                                        )
                                        mergeFavoritesFromVault(session, existing)
                                        _state.update { it.copy(connecting = false) }
                                        connect(key)
                                    } catch (_: Exception) {
                                        serverError("تعذّر فك خزنة الحساب.")
                                    }
                                }
                                existing != null -> serverError(
                                    "خزنة هذا الحساب محمية بكلمة مرور. سجّل دخولك بالإيميل وكلمة المرور مرة واحدة لاسترجاعها."
                                )
                                !currentKey.isNullOrBlank() -> {
                                    when (val up = SupabaseVault.uploadVault(
                                        session,
                                        SupabaseVault.withFavs(
                                            SupabaseVault.encryptVaultForGoogle(
                                                session.userId, currentKey
                                            ),
                                            localFavKeys()
                                        )
                                    )) {
                                        is SupabaseVault.Result.Err -> serverError(up.message)
                                        is SupabaseVault.Result.Ok ->
                                            _state.update {
                                                it.copy(
                                                    connecting = false,
                                                    message = "تم ربط حساب Google — مفتاحك محفوظ الآن."
                                                )
                                            }
                                    }
                                }
                                else -> serverError(
                                    "سجّلت دخولك بـGoogle. الصق مفتاح TorBox مرة واحدة وسيُحفظ في حسابك."
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun serverSignOut() {
        viewModelScope.launch { store.clearServerSession() }
    }

    private suspend fun restoreFromVault(
        session: SupabaseVault.Session, password: String
    ) {
        when (val vault = SupabaseVault.fetchVault(session)) {
            is SupabaseVault.Result.Err -> serverError(vault.message)
            is SupabaseVault.Result.Ok -> {
                val existing = vault.value
                if (existing == null) {
                    serverError("لا توجد خزنة مربوطة بهذا الحساب بعد.")
                    return
                }
                val key = try {
                    if (SupabaseVault.isGoogleVault(existing)) {
                        SupabaseVault.decryptGoogleVault(session.userId, existing)
                    } else {
                        SupabaseVault.decryptVault(password, existing)
                    }
                } catch (_: Exception) {
                    serverError("كلمة المرور غير صحيحة."); return
                }
                store.saveServerSession(session.email, session.refreshToken)
                mergeFavoritesFromVault(session, existing)
                _state.update { it.copy(connecting = false) }
                connect(key)
            }
        }
    }

    private suspend fun uploadVaultAndConnect(
        session: SupabaseVault.Session, password: String, apiKey: String
    ) {
        val existing = when (val v = SupabaseVault.fetchVault(session)) {
            is SupabaseVault.Result.Err -> { serverError(v.message); return }
            is SupabaseVault.Result.Ok -> v.value
        }
        val mergedFavs = SupabaseVault.favsFromVault(existing) + localFavKeys()
        applyFavKeys(mergedFavs)
        val vault = SupabaseVault.withFavs(
            SupabaseVault.encryptVault(password, apiKey), mergedFavs
        )
        when (val up = SupabaseVault.uploadVault(session, vault, exactFavs = true)) {
            is SupabaseVault.Result.Err -> serverError(up.message)
            is SupabaseVault.Result.Ok -> {
                store.saveServerSession(session.email, session.refreshToken)
                _state.update {
                    it.copy(
                        connecting = false,
                        message = "تم ربط حسابك الخادمي — مفتاحك محفوظ ومشفّر."
                    )
                }
                if (!_state.value.connected) connect(apiKey)
            }
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            autoRefreshJob?.cancel()
            container.apiKey = null
            store.clearApiKey()
            _state.value = UiState(checkingSession = false)
        }
    }

    fun refreshAll(initial: Boolean = false) {
        if (!_state.value.connected && !initial) return
        viewModelScope.launch {
            _state.update {
                it.copy(loading = initial && it.items.isEmpty(), refreshing = !initial, error = null)
            }
            val userResult = repository.user()
            val statsResult = repository.stats()
            val itemsResult = repository.allItems()
            val queuedResult = repository.queued()
            val notificationsResult =
                if (notificationsEnabled.value) repository.notifications() else null

            _state.update { current ->
                var next = current.copy(loading = false, refreshing = false)
                if (userResult is ApiResult.Success) next = next.copy(user = userResult.data)
                if (statsResult is ApiResult.Success) next = next.copy(stats = statsResult.data)
                when (itemsResult) {
                    is ApiResult.Success -> next = next.copy(
                        items = itemsResult.data, offlineSnapshot = false,
                        lastUpdated = System.currentTimeMillis()
                    )
                    is ApiResult.Failure -> next = next.copy(error = itemsResult.message)
                }
                if (queuedResult is ApiResult.Success) next = next.copy(queued = queuedResult.data)
                if (notificationsResult is ApiResult.Success) {
                    next = next.copy(notifications = notificationsResult.data)
                }
                next
            }
        }
    }

    private fun startAutoRefresh() {
        autoRefreshJob?.cancel()
        autoRefreshJob = viewModelScope.launch {
            while (true) {
                val seconds = refreshSeconds.value
                delay((if (seconds <= 0) 30 else seconds) * 1000L)
                if (refreshSeconds.value > 0 && _state.value.connected &&
                    _state.value.items.any { it.isDownloading }
                ) {
                    refreshAll()
                }
            }
        }
    }

    fun search(query: String) {
        val q = query.trim()
        if (q.isBlank()) {
            _state.update { it.copy(searchResults = null) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(searching = true, error = null) }
            when (val result = repository.search(q)) {
                is ApiResult.Success -> _state.update {
                    it.copy(searching = false, searchResults = result.data)
                }
                is ApiResult.Failure -> _state.update {
                    it.copy(searching = false, error = result.message)
                }
            }
        }
    }

    fun clearSearch() = _state.update { it.copy(searchResults = null, searching = false) }

    fun addMagnet(magnet: String, asQueued: Boolean, onlyCached: Boolean, onDone: () -> Unit) =
        runAction(onDone) { repository.addMagnet(magnet, asQueued, onlyCached) }

    fun addTorrentFile(name: String, bytes: ByteArray, asQueued: Boolean, onDone: () -> Unit) =
        runAction(onDone) { repository.addTorrentFile(name, bytes, asQueued) }

    fun addWebLink(link: String, password: String?, asQueued: Boolean, onlyCached: Boolean, onDone: () -> Unit) =
        runAction(onDone) { repository.addWebLink(link, password, asQueued, onlyCached) }

    fun addUsenetLink(link: String, password: String?, asQueued: Boolean, onDone: () -> Unit) =
        runAction(onDone) { repository.addUsenetLink(link, password, asQueued) }

    fun addUsenetFile(name: String, bytes: ByteArray, asQueued: Boolean, onDone: () -> Unit) =
        runAction(onDone) { repository.addUsenetFile(name, bytes, asQueued) }

    fun control(item: DownloadItem, operation: String) =
        runAction { repository.control(item, operation) }

    fun editItem(item: DownloadItem, name: String?, tags: List<String>?, airlocked: Boolean?) =
        runAction { repository.edit(item, name, tags, airlocked) }

    fun controlQueued(id: Long, operation: String) =
        runAction { repository.controlQueued(id, operation) }

    fun clearNotifications() = runAction { repository.clearNotifications() }
    fun testNotification() = runAction { repository.testNotification() }

    suspend fun downloadLink(item: DownloadItem, fileId: Int?, zip: Boolean = false): String? =
        when (val result = repository.downloadLink(item, fileId, zip)) {
            is ApiResult.Success -> result.data
            is ApiResult.Failure -> {
                _state.update { it.copy(error = result.message) }; null
            }
        }

    /**
     * Playable URL for the in-app/external player. TorBox HLS web streaming
     * is plan-gated (Essential returns "not allowed to use web streaming"),
     * while the direct CDN download link plays fine — same as the official
     * web player and the test/movies sites. Try HLS silently, fall back to
     * the direct link.
     */
    suspend fun streamUrl(item: DownloadItem, fileId: Int?): String? {
        when (val result = repository.stream(item, fileId)) {
            is ApiResult.Success -> {
                val url = result.data.hlsUrl ?: result.data.webdavUrl
                if (url != null) return url
            }
            is ApiResult.Failure -> Unit // fall through to the direct link
        }
        return downloadLink(item, fileId)
    }

    // ---- favorites account sync (vault `favs`, union-merge, never shrink
    // except an explicit user un-save) ----

    private fun favKey(type: String, itemId: Long) = "$type:$itemId"

    private suspend fun localFavKeys(): Set<String> =
        dao.favoritesOnce().map { favKey(it.type, it.itemId) }.toSet()

    private suspend fun applyFavKeys(keys: Set<String>) {
        val local = localFavKeys()
        keys.filter { it !in local }.forEach { key ->
            val type = key.substringBeforeLast(":")
            val id = key.substringAfterLast(":").toLongOrNull()
            if (type.isNotBlank() && id != null) dao.addFavorite(FavoriteEntity(type, id))
        }
    }

    /** Union server+local favorites; write back only if local added some. */
    private suspend fun mergeFavoritesFromVault(
        session: SupabaseVault.Session,
        vault: com.google.gson.JsonObject
    ) {
        val server = SupabaseVault.favsFromVault(vault)
        val merged = server + localFavKeys()
        applyFavKeys(merged)
        if (merged != server) {
            SupabaseVault.uploadVault(
                session, SupabaseVault.withFavs(vault, merged), exactFavs = true
            )
        }
    }

    /**
     * Sync favorites with the linked server account. No linked account =
     * local only (synced on link). Failed server read = no write.
     * [removedKey] is the one item the user explicitly un-saved.
     */
    private suspend fun syncFavorites(removedKey: String? = null) {
        val refreshToken = store.serverRefreshToken() ?: return
        val session = when (val r = SupabaseVault.refresh(refreshToken)) {
            is SupabaseVault.Result.Err -> return
            is SupabaseVault.Result.Ok -> r.value
        }
        store.saveServerSession(session.email, session.refreshToken)
        val vault = when (val v = SupabaseVault.fetchVault(session)) {
            is SupabaseVault.Result.Err -> return // failed read: never write
            is SupabaseVault.Result.Ok -> v.value ?: return
        }
        val merged = (SupabaseVault.favsFromVault(vault) + localFavKeys()) -
            setOfNotNull(removedKey)
        applyFavKeys(merged)
        if (merged != SupabaseVault.favsFromVault(vault)) {
            SupabaseVault.uploadVault(
                session, SupabaseVault.withFavs(vault, merged), exactFavs = true
            )
        }
    }

    fun toggleFavorite(item: DownloadItem) {
        viewModelScope.launch {
            val exists = favorites.value.any { it.type == item.type.apiName && it.itemId == item.id }
            if (exists) dao.removeFavorite(item.type.apiName, item.id)
            else dao.addFavorite(FavoriteEntity(item.type.apiName, item.id))
            syncFavorites(
                removedKey = if (exists) favKey(item.type.apiName, item.id) else null
            )
        }
    }

    fun isFavorite(item: DownloadItem): Boolean =
        favorites.value.any { it.type == item.type.apiName && it.itemId == item.id }

    fun addCategory(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { dao.addCategory(CategoryEntity(name = name.trim())) }
    }

    fun deleteCategory(id: Long) {
        viewModelScope.launch {
            dao.clearCategoryItems(id)
            dao.deleteCategory(id)
        }
    }

    fun toggleItemCategory(item: DownloadItem, categoryId: Long) {
        viewModelScope.launch {
            val exists = itemCategories.value.any {
                it.type == item.type.apiName && it.itemId == item.id && it.categoryId == categoryId
            }
            if (exists) dao.unassignCategory(item.type.apiName, item.id, categoryId)
            else dao.assignCategory(ItemCategoryEntity(item.type.apiName, item.id, categoryId))
        }
    }

    fun setPlayerMode(mode: PlayerMode) {
        viewModelScope.launch { store.setPlayerMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { store.setLanguage(language.code) }
    }

    fun setRefreshSeconds(seconds: Int) {
        viewModelScope.launch { store.setRefreshSeconds(seconds) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { store.setThemeMode(mode) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            store.setNotificationsEnabled(enabled)
            if (enabled) refreshAll()
            else _state.update { it.copy(notifications = emptyList()) }
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            repository.clearCache()
            _state.update { it.copy(message = "Local cache cleared.") }
        }
    }

    fun consumeError() = _state.update { it.copy(error = null) }
    fun consumeMessage() = _state.update { it.copy(message = null) }
    fun showMessage(message: String) = _state.update { it.copy(message = message) }

    private fun runAction(
        onDone: (() -> Unit)? = null,
        block: suspend () -> ApiResult<*>
    ) {
        viewModelScope.launch {
            _state.update { it.copy(error = null) }
            when (val result = block()) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(message = result.detail?.takeIf { d -> d.isNotBlank() } ?: "Done.")
                    }
                    onDone?.invoke()
                    refreshAll()
                }
                is ApiResult.Failure -> _state.update { it.copy(error = result.message) }
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    AppViewModel(container) as T
            }
    }
}
