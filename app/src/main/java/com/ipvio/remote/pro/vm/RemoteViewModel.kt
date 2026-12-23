package com.ipvio.remote.pro.vm

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ipvio.remote.pro.data.*
import com.ipvio.remote.pro.notifications.IpvioNotificationHelper
import com.ipvio.remote.pro.notifications.RemoteActionReceiver
import com.ipvio.remote.pro.notifications.RemoteNotificationBus
import com.ipvio.remote.pro.ui.theme.AppThemeId
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class AppTab { CONNECT, REMOTE, SEARCH, SETUP }

enum class SearchSection(val wire: String) {
    HOME("home"),
    LIVE("l"),
    MOVIES("m"),
    SERIES("s"),
    EPG("epg"),
    SPORT("sport")
}

data class UiState(
    val activeTab: AppTab = AppTab.REMOTE,
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val isReconnecting: Boolean = false,
    val currentDevice: SavedDevice? = null,
    val latencyMs: Long = 0L,
    val savedDevices: List<SavedDevice> = emptyList(),
    val discoveredDevices: List<DiscoveredDevice> = emptyList(),

    // Scan diagnostics
    val isScanning: Boolean = false,
    val scanProgress: Float = 0f,
    val subnetLabel: String = "",
    val scanChecked: Int = 0,
    val scanTotal: Int = 0,
    val scanWifiBound: Boolean = false,
    val scanLastDiag: String = "",

    // User preferences
    val autoConnect: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val keepScreenOn: Boolean = true,
    val hardwareVolumeControl: Boolean = false,
    val touchpadMode: Boolean = false,
    val quickRemoteNotif: Boolean = true,
    val smartAlertsNotif: Boolean = true,
    val themeId: AppThemeId = AppThemeId.IPVIO_NAVY,
    val appLanguage: AppLanguage = AppLanguage.AR,
    val searchViewMode: SearchViewMode = SearchViewMode.GRID,

    // Auth / Pairing / Messages
    val lockoutSeconds: Int = 0,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val pinPromptDevice: DiscoveredDevice? = null,
    val pinPromptWrongCode: Boolean = false,
    val showQrScanner: Boolean = false,
    val pendingSharedM3uUrl: String? = null,

    // Playback, Sleep Timer & Colour Keys
    val playback: PlaybackState = PlaybackState(),
    val sleepMinutesLeft: Int = 0,
    val sleepTotalMinutes: Int = 0,
    val colourKeys: ColourKeysConfig = ColourKeysConfig(),

    // Playlists & Primary Playlist
    val playlists: List<PlaylistItem> = emptyList(),
    val isLoadingPlaylists: Boolean = false,
    val isSendingPlaylist: Boolean = false,
    val primaryPlaylistIndex: Int = -1,
    val primaryPlaylistHost: String = "",

    // Search, EPG & Browse
    val searchQuery: String = "",
    val searchSection: SearchSection = SearchSection.HOME,
    val isSearching: Boolean = false,
    val searchResponse: SearchResponse = SearchResponse(),
    val epgUpcoming: Boolean = false,
    val progHits: List<ProgHit> = emptyList(),
    val resumeItems: List<ResumeItem> = emptyList(),
    val liveCategories: List<CategoryItem> = emptyList(),
    val browseCategories: List<CategoryItem> = emptyList(),
    val favoriteChannels: List<MediaItem> = emptyList(),

    // Drill-down category & VOD/Series modal
    val selectedCategory: String? = null,
    val selectedCategoryKind: String = "m",
    val categoryItems: List<MediaItem> = emptyList(),
    val categoryNextCursor: String? = null,
    val isLoadingCategory: Boolean = false,
    val selectedInfo: MediaInfo? = null,
    val selectedMediaItem: MediaItem? = null,
    val seriesEpisodes: List<EpisodeItem> = emptyList(),
    val isLoadingInfo: Boolean = false,

    // Sports Hub & Favorite Leagues/Teams
    val sportFilter: String = "today",
    val sportOff: Boolean = false,
    val sportGames: List<SportGame> = emptyList(),
    val isLoadingSports: Boolean = false,
    val sportLeagues: List<SportLeague> = emptyList(),
    val sportTeams: List<SportTeam> = emptyList(),
    val selectedLeaguePath: String? = null,

    // TV Setup, Managed Categories ("live" | "movie" | "series") & Parental
    val tvLangs: TvLangsResponse = TvLangsResponse(),
    val managedArea: String = "live",
    val managedCategories: List<ManagedCategory> = emptyList(),
    val isLoadingManagedCats: Boolean = false,
    val adultState: AdultState = AdultState(),
    val hasDeviceSnapshot: Boolean = false,
    val isRunningSnapshot: Boolean = false
) {
    val isAr: Boolean get() = appLanguage == AppLanguage.AR
    val activePlaylist: PlaylistItem? get() = playlists.firstOrNull { it.active }
}

class RemoteViewModel(application: Application) : AndroidViewModel(application) {

    private val store = DeviceStore(application)
    private val api = IpvioApi(application)

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var scanJob: Job? = null
    private var pollJob: Job? = null
    private var sportWatchJob: Job? = null
    private var searchJob: Job? = null
    private var lockoutJob: Job? = null
    private var sleepJob: Job? = null
    private var toastJob: Job? = null
    private var skipCoalesceJob: Job? = null
    private var pendingSkipDelta: Int = 0
    private var consecutivePollErrors = 0

    // Notification deduplication & throttling state
    private var lastNotifSignature: String = ""
    private var lastNotifPosSec: Long = -100L
    private val notifiedLiveMatchKeys = HashSet<String>()
    private var seededInitialLiveMatches = false

    init {
        IpvioNotificationHelper.ensureChannels(application)

        // Listen to background notification action events (e.g. Cancel Sleep Timer / State Refresh)
        viewModelScope.launch {
            RemoteNotificationBus.events.collect { ev ->
                when (ev) {
                    RemoteActionReceiver.ACTION_CANCEL_SLEEP -> setSleepTimer(0)
                    RemoteActionReceiver.ACTION_REFRESH_STATE -> {
                        if (_uiState.value.isConnected) {
                            delay(180)
                            (api.getState() as? ApiResult.Success)?.let { r ->
                                _uiState.update { it.copy(playback = r.data, latencyMs = r.latencyMs) }
                                syncQuickRemoteNotification(force = true)
                            }
                        }
                    }
                }
            }
        }

        viewModelScope.launch {
            store.prefsFlow.collect { prefs ->
                val curId = _uiState.value.currentDevice?.id
                val updatedCur = curId?.let { id -> prefs.savedDevices.firstOrNull { it.id == id } }
                    ?: _uiState.value.currentDevice
                val prevQuickNotif = _uiState.value.quickRemoteNotif
                _uiState.update {
                    it.copy(
                        savedDevices = prefs.savedDevices,
                        currentDevice = updatedCur,
                        primaryPlaylistIndex = updatedCur?.primaryPlaylistIndex ?: it.primaryPlaylistIndex,
                        primaryPlaylistHost = updatedCur?.primaryPlaylistHost ?: it.primaryPlaylistHost,
                        autoConnect = prefs.autoConnect,
                        hapticsEnabled = prefs.hapticsEnabled,
                        keepScreenOn = prefs.keepScreenOn,
                        hardwareVolumeControl = prefs.hardwareVolumeControl,
                        touchpadMode = prefs.touchpadMode,
                        quickRemoteNotif = prefs.quickRemoteNotif,
                        smartAlertsNotif = prefs.smartAlertsNotif,
                        themeId = prefs.themeId,
                        appLanguage = prefs.appLanguage,
                        searchViewMode = prefs.searchViewMode
                    )
                }
                if (!prefs.quickRemoteNotif && prevQuickNotif) {
                    IpvioNotificationHelper.cancelQuickRemoteNotification(getApplication())
                    lastNotifSignature = ""
                } else if (prefs.quickRemoteNotif && !prevQuickNotif && _uiState.value.isConnected) {
                    syncQuickRemoteNotification(force = true)
                }
                if (prefs.smartAlertsNotif) {
                    com.ipvio.remote.pro.workers.MatchAlertWorker.schedule(getApplication())
                } else {
                    com.ipvio.remote.pro.workers.MatchAlertWorker.cancel(getApplication())
                }
            }
        }

        // Bootstrap auto-connect or LAN scan
        viewModelScope.launch {
            val prefs = store.prefsFlow.first()
            val subnets = LanScanner.detectLocalSubnets(getApplication())
            _uiState.update { it.copy(subnetLabel = subnets.joinToString(", ") { s -> "$s.x" }) }
            if (prefs.autoConnect) {
                val candidate = prefs.savedDevices.firstOrNull { it.id == prefs.lastDeviceId }
                    ?: prefs.savedDevices.firstOrNull()
                if (candidate != null && candidate.code.length == 4) {
                    val ok = connectSuspend(candidate.host, candidate.port, candidate.code, candidate.name, silent = true)
                    if (!ok) {
                        _uiState.update { it.copy(activeTab = AppTab.CONNECT) }
                        startScan()
                    }
                } else {
                    _uiState.update { it.copy(activeTab = AppTab.CONNECT) }
                    startScan()
                }
            } else {
                _uiState.update { it.copy(activeTab = AppTab.CONNECT) }
            }
        }
    }

    override fun onCleared() {
        IpvioNotificationHelper.cancelQuickRemoteNotification(getApplication())
        IpvioNotificationHelper.cancelSleepTimerNotification(getApplication())
        super.onCleared()
    }

    private fun syncQuickRemoteNotification(force: Boolean = false) {
        val st = _uiState.value
        val app = getApplication<Application>()
        if (!st.isConnected || !st.quickRemoteNotif || st.currentDevice == null) {
            IpvioNotificationHelper.cancelQuickRemoteNotification(app)
            lastNotifSignature = ""
            return
        }
        val pb = st.playback
        val sig = "${st.currentDevice.id}|${pb.active}|${pb.title}|${pb.playing}|${pb.live}|${st.isAr}"
        val posMovedEnough = !pb.live && abs(pb.posSec - lastNotifPosSec) >= 10L
        if (force || sig != lastNotifSignature || posMovedEnough) {
            lastNotifSignature = sig
            lastNotifPosSec = pb.posSec
            IpvioNotificationHelper.updateQuickRemoteNotification(
                context = app,
                device = st.currentDevice,
                playback = pb,
                latencyMs = st.latencyMs,
                isAr = st.isAr
            )
        }
    }

    private fun flashStatus(msgAr: String, msgEn: String) {
        toastJob?.cancel()
        val text = if (_uiState.value.isAr) msgAr else msgEn
        _uiState.update { it.copy(statusMessage = text, errorMessage = null) }
        toastJob = viewModelScope.launch {
            delay(2800)
            _uiState.update { if (it.statusMessage == text) it.copy(statusMessage = null) else it }
        }
    }

    private fun flashError(msgAr: String, msgEn: String) {
        toastJob?.cancel()
        val text = if (_uiState.value.isAr) msgAr else msgEn
        _uiState.update { it.copy(errorMessage = text) }
        toastJob = viewModelScope.launch {
            delay(3500)
            _uiState.update { if (it.errorMessage == text) it.copy(errorMessage = null) else it }
        }
    }

    fun clearBanner() = _uiState.update { it.copy(statusMessage = null, errorMessage = null) }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
        if (_uiState.value.isConnected) {
            when (tab) {
                AppTab.REMOTE -> loadColourKeys()
                AppTab.SEARCH -> {
                    if (_uiState.value.playlists.isEmpty()) loadPlaylists()
                    if (_uiState.value.resumeItems.isEmpty() && _uiState.value.liveCategories.isEmpty()) {
                        loadBrowseHome()
                    }
                }
                AppTab.SETUP -> {
                    loadPlaylists()
                    loadTvLanguages()
                    loadAdultState()
                    if (_uiState.value.managedCategories.isEmpty()) {
                        loadManagedCategories(_uiState.value.managedArea, silent = false)
                    }
                }
                AppTab.CONNECT -> {}
            }
        }
    }

    // Preferences
    fun setTheme(theme: AppThemeId) = viewModelScope.launch { store.setTheme(theme) }
    fun setAppLanguage(lang: AppLanguage) = viewModelScope.launch { store.setAppLanguage(lang) }
    fun setSearchViewMode(mode: SearchViewMode) = viewModelScope.launch { store.setSearchViewMode(mode) }
    fun toggleAutoConnect() = viewModelScope.launch { store.setAutoConnect(!_uiState.value.autoConnect) }
    fun toggleHaptics() = viewModelScope.launch { store.setHaptics(!_uiState.value.hapticsEnabled) }
    fun toggleKeepScreenOn() = viewModelScope.launch { store.setKeepScreenOn(!_uiState.value.keepScreenOn) }
    fun toggleHardwareVolume() = viewModelScope.launch { store.setHardwareVolume(!_uiState.value.hardwareVolumeControl) }
    fun toggleTouchpadMode() = viewModelScope.launch { store.setTouchpadMode(!_uiState.value.touchpadMode) }
    fun toggleQuickRemoteNotif() = viewModelScope.launch { store.setQuickRemoteNotif(!_uiState.value.quickRemoteNotif) }
    fun toggleSmartAlertsNotif() = viewModelScope.launch { store.setSmartAlertsNotif(!_uiState.value.smartAlertsNotif) }
    fun setShowQrScanner(show: Boolean) = _uiState.update { it.copy(showQrScanner = show) }

    fun sendTestNotification() {
        val st = _uiState.value
        val ok = IpvioNotificationHelper.sendTestNotification(getApplication(), st.currentDevice, st.isAr)
        if (ok) {
            if (st.isConnected && st.quickRemoteNotif) syncQuickRemoteNotification(force = true)
            flashStatus("تم إرسال إشعار تجريبي — اسحب ستارة الإشعارات", "Test notification sent — check notification shade")
        } else {
            flashError("فعّل إذن الإشعارات للتطبيق من إعدادات النظام", "Please grant Notification permission in system settings")
        }
    }

    // Discovery & Pairing
    fun startScan() {
        if (scanJob?.isActive == true) return
        val app = getApplication<Application>()
        val priority = _uiState.value.savedDevices.map { it.host }.distinct()
        _uiState.update {
            it.copy(
                isScanning = true,
                scanProgress = 0f,
                discoveredDevices = emptyList(),
                errorMessage = null
            )
        }
        scanJob = viewModelScope.launch {
            LanScanner.scanLan(
                context = app,
                priorityHosts = priority,
                onStatus = { st ->
                    _uiState.update {
                        it.copy(
                            scanProgress = st.progress,
                            subnetLabel = st.subnets.joinToString(", ") { s -> "$s.x" },
                            scanChecked = st.checkedHosts,
                            scanTotal = st.totalHosts,
                            scanWifiBound = st.wifiBound,
                            scanLastDiag = st.lastDiag
                        )
                    }
                },
                onFound = { dev ->
                    _uiState.update { st ->
                        if (st.discoveredDevices.any { it.id == dev.id }) st
                        else st.copy(discoveredDevices = (st.discoveredDevices + dev).sortedBy { it.latencyMs })
                    }
                }
            )
            _uiState.update { it.copy(isScanning = false, scanProgress = 1f) }
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        _uiState.update { it.copy(isScanning = false) }
    }

    fun promptPinForDiscovered(dev: DiscoveredDevice) {
        val saved = _uiState.value.savedDevices.firstOrNull { it.id == dev.id }
        if (saved != null && saved.code.length == 4) {
            connectFromUi(saved.host, saved.port, saved.code, saved.name)
        } else {
            _uiState.update { it.copy(pinPromptDevice = dev, pinPromptWrongCode = false) }
        }
    }

    fun dismissPinPrompt() = _uiState.update { it.copy(pinPromptDevice = null, pinPromptWrongCode = false) }

    fun handleDeepLinkOrQr(rawUrl: String) {
        val parsed = LanScanner.parseRemoteUrl(rawUrl)
        if (parsed == null) {
            flashError("رابط أو QR غير صالح", "Invalid URL or QR code")
            return
        }
        _uiState.update { it.copy(showQrScanner = false) }
        if (parsed.code.length == 4) {
            connectFromUi(parsed.host, parsed.port, parsed.code)
        } else {
            _uiState.update {
                it.copy(
                    activeTab = AppTab.CONNECT,
                    pinPromptDevice = DiscoveredDevice(host = parsed.host, port = parsed.port),
                    pinPromptWrongCode = false
                )
            }
        }
    }

    /** Handles Android ACTION_SEND shared text: pairing links auto-pair, M3U URLs pre-fill Setup. */
    fun handleSharedText(rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) return
        val lower = trimmed.lowercase()
        val isM3u = lower.contains(".m3u") || lower.contains("type=m3u") || lower.contains("get.php?")
        if (isM3u && (lower.startsWith("http://") || lower.startsWith("https://"))) {
            _uiState.update { it.copy(pendingSharedM3uUrl = trimmed, activeTab = AppTab.SETUP) }
            flashStatus("تم استلام رابط قائمة M3U — راجعه وأرسله", "M3U link received — review & send in Setup")
            return
        }
        if (trimmed.contains("/r") || trimmed.contains("code=")) {
            handleDeepLinkOrQr(trimmed)
        }
    }

    fun clearPendingSharedM3u() {
        _uiState.update { it.copy(pendingSharedM3uUrl = null) }
    }

    suspend fun buildBackupJson(includePins: Boolean = false): String {
        val prefs = store.prefsFlow.first()
        return store.exportSettingsJson(prefs, includePins = includePins)
    }

    fun restoreBackupJson(rawJson: String) {
        viewModelScope.launch {
            store.importSettingsJson(rawJson)
                .onSuccess { count ->
                    flashStatus("تم استيراد الإعدادات ($count جهاز)", "Settings restored ($count devices)")
                }
                .onFailure {
                    flashError("ملف النسخة الاحتياطية غير صالح", "Invalid backup JSON file")
                }
        }
    }

    fun connectSaved(dev: SavedDevice) {
        if (dev.code.length == 4) {
            connectFromUi(dev.host, dev.port, dev.code, dev.name)
        } else {
            _uiState.update {
                it.copy(
                    pinPromptDevice = DiscoveredDevice(dev.host, dev.port, name = dev.name),
                    pinPromptWrongCode = false
                )
            }
        }
    }

    fun removeSaved(dev: SavedDevice) {
        viewModelScope.launch {
            store.removeDevice(dev.id)
            if (_uiState.value.currentDevice?.id == dev.id) disconnect()
        }
    }

    fun connectFromUi(hostInput: String, portInput: Int, codeInput: String, name: String = "IPVIO Stream TV") {
        if (_uiState.value.lockoutSeconds > 0) return
        val maybeParsed = if (hostInput.contains("/") || hostInput.contains("?") || hostInput.contains(":")) {
            LanScanner.parseRemoteUrl(hostInput)
        } else null
        val host = maybeParsed?.host ?: LanScanner.normalizeDigits(hostInput).trim()
        val port = maybeParsed?.port ?: portInput
        val code = (maybeParsed?.code?.takeIf { it.length == 4 } ?: LanScanner.normalizeDigits(codeInput).trim())
        if (host.isBlank() || code.length != 4) {
            flashError("أدخل عنوان IP صحيح وكود من 4 أرقام", "Enter a valid IP and 4-digit PIN")
            return
        }
        viewModelScope.launch {
            connectSuspend(host, port, code, name, silent = false)
        }
    }

    private suspend fun connectSuspend(
        host: String,
        port: Int,
        code: String,
        name: String = "IPVIO Stream TV",
        silent: Boolean
    ): Boolean {
        _uiState.update { it.copy(isConnecting = true, errorMessage = null) }
        api.configure(host, port, code)
        return when (val r = api.getState()) {
            is ApiResult.Success -> {
                stopScan()
                val existing = _uiState.value.savedDevices.firstOrNull { it.id == "$host:$port" }
                val saved = SavedDevice(
                    host = host,
                    port = port,
                    code = code,
                    name = existing?.name ?: name,
                    primaryPlaylistIndex = existing?.primaryPlaylistIndex ?: -1,
                    primaryPlaylistHost = existing?.primaryPlaylistHost.orEmpty()
                )
                store.saveDevice(saved)
                consecutivePollErrors = 0
                seededInitialLiveMatches = false
                notifiedLiveMatchKeys.clear()
                val hasSnap = store.getDeviceSnapshot(saved.id) != null
                _uiState.update {
                    it.copy(
                        isConnecting = false,
                        isConnected = true,
                        currentDevice = saved,
                        latencyMs = r.latencyMs,
                        playback = r.data,
                        pinPromptDevice = null,
                        pinPromptWrongCode = false,
                        primaryPlaylistIndex = saved.primaryPlaylistIndex,
                        primaryPlaylistHost = saved.primaryPlaylistHost,
                        hasDeviceSnapshot = hasSnap,
                        activeTab = AppTab.REMOTE
                    )
                }
                syncQuickRemoteNotification(force = true)
                startPolling()
                startSportMatchAlertWatcher()
                loadColourKeys()
                loadPlaylists()
                loadBrowseHome()
                loadManagedCategories(_uiState.value.managedArea, silent = true)
                flashStatus("متصل بـ $host", "Connected to $host")
                true
            }
            is ApiResult.WrongCode -> {
                _uiState.update {
                    it.copy(
                        isConnecting = false,
                        isConnected = false,
                        pinPromptDevice = it.pinPromptDevice ?: DiscoveredDevice(host, port, name = name),
                        pinPromptWrongCode = true
                    )
                }
                if (!silent) flashError("كود الاقتران غير صحيح (403)", "Wrong pairing PIN (403)")
                false
            }
            is ApiResult.Locked -> {
                _uiState.update { it.copy(isConnecting = false, isConnected = false) }
                startLockoutCountdown()
                false
            }
            is ApiResult.Error -> {
                _uiState.update { it.copy(isConnecting = false, isConnected = false) }
                if (!silent) flashError("تعذر الاتصال بـ $host:$port (${r.message})", "Cannot reach $host:$port (${r.message})")
                false
            }
        }
    }

    private fun startLockoutCountdown() {
        lockoutJob?.cancel()
        lockoutJob = viewModelScope.launch {
            for (s in 60 downTo 1) {
                _uiState.update { it.copy(lockoutSeconds = s) }
                delay(1000)
            }
            _uiState.update { it.copy(lockoutSeconds = 0) }
        }
    }

    fun disconnect() {
        pollJob?.cancel()
        sportWatchJob?.cancel()
        IpvioNotificationHelper.cancelQuickRemoteNotification(getApplication())
        lastNotifSignature = ""
        _uiState.update {
            it.copy(
                isConnected = false,
                playback = PlaybackState(),
                latencyMs = 0L,
                activeTab = AppTab.CONNECT
            )
        }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (isActive && _uiState.value.isConnected) {
                when (val r = api.getState()) {
                    is ApiResult.Success -> {
                        consecutivePollErrors = 0
                        _uiState.update { it.copy(playback = r.data, latencyMs = r.latencyMs) }
                        syncQuickRemoteNotification(force = false)
                    }
                    is ApiResult.WrongCode -> {
                        val cur = _uiState.value.currentDevice
                        IpvioNotificationHelper.cancelQuickRemoteNotification(getApplication())
                        if (_uiState.value.smartAlertsNotif && cur != null) {
                            IpvioNotificationHelper.notifyPinRotated(getApplication(), cur.host, _uiState.value.isAr)
                        }
                        _uiState.update {
                            it.copy(
                                isConnected = false,
                                activeTab = AppTab.CONNECT,
                                pinPromptDevice = cur?.let { d -> DiscoveredDevice(d.host, d.port, name = d.name) },
                                pinPromptWrongCode = true
                            )
                        }
                        flashError("تغيّر كود الاقتران على التلفزيون", "TV pairing PIN changed")
                        break
                    }
                    is ApiResult.Locked -> {
                        startLockoutCountdown()
                        break
                    }
                    is ApiResult.Error -> {
                        consecutivePollErrors++
                        val backoffMs = when (consecutivePollErrors) {
                            1 -> 1000L
                            2 -> 2000L
                            3 -> 4000L
                            else -> 10000L
                        }
                        if (consecutivePollErrors >= 5) {
                            IpvioNotificationHelper.cancelQuickRemoteNotification(getApplication())
                            _uiState.update { it.copy(isConnected = false, isReconnecting = false) }
                            break
                        } else {
                            _uiState.update { it.copy(isReconnecting = true) }
                            delay(backoffMs)
                            continue
                        }
                    }
                }
                if (_uiState.value.isReconnecting) {
                    _uiState.update { it.copy(isReconnecting = false) }
                }
                delay(1700)
            }
        }
    }

    /** Background watcher that alerts the user when a pinned or favorite match goes LIVE on TV. */
    private fun startSportMatchAlertWatcher() {
        sportWatchJob?.cancel()
        sportWatchJob = viewModelScope.launch {
            delay(8_000L)
            while (isActive && _uiState.value.isConnected) {
                if (_uiState.value.smartAlertsNotif) {
                    val pinned = (api.getSports("mine") as? ApiResult.Success)?.data?.second.orEmpty()
                    val favs = (api.getSports("fav") as? ApiResult.Success)?.data?.second.orEmpty()
                    val tracked = (pinned + favs).distinctBy { it.key }
                    val dev = _uiState.value.currentDevice
                    if (dev != null) {
                        for (g in tracked) {
                            if (g.state == 1 && g.key.isNotBlank()) {
                                if (!seededInitialLiveMatches) {
                                    // Seed already-live matches on initial connect so we only alert on new kickoffs or unnotified pinned matches
                                    if (g.pinned && notifiedLiveMatchKeys.add(g.key)) {
                                        IpvioNotificationHelper.notifyMatchKickoff(getApplication(), g, dev, _uiState.value.isAr)
                                    } else {
                                        notifiedLiveMatchKeys.add(g.key)
                                    }
                                } else if (notifiedLiveMatchKeys.add(g.key)) {
                                    IpvioNotificationHelper.notifyMatchKickoff(getApplication(), g, dev, _uiState.value.isAr)
                                }
                            }
                        }
                        seededInitialLiveMatches = true
                    }
                }
                delay(75_000L)
            }
        }
    }

    // Remote Keys, Verified Playback Controls (skip, pause, vol, stop), Hardware Volume & Sleep Timer
    fun sendKey(key: RemoteKey, hold: Boolean = false, repeat: Int = 0) {
        if (!_uiState.value.isConnected) {
            _uiState.update { it.copy(activeTab = AppTab.CONNECT) }
            return
        }
        viewModelScope.launch {
            api.sendKey(key, hold = hold, repeat = repeat)
        }
    }

    /** Smart Play/Pause: uses `/api/ctl?c=pause` during active playback (ExoPlayer direct) or `/api/key?k=playpause` otherwise. */
    fun togglePlayPause() {
        val st = _uiState.value
        if (!st.isConnected) {
            _uiState.update { it.copy(activeTab = AppTab.CONNECT) }
            return
        }
        if (st.playback.active) {
            _uiState.update { it.copy(playback = it.playback.copy(playing = !it.playback.playing)) }
            control("pause", "")
        } else {
            sendKey(RemoteKey.PLAY_PAUSE, hold = false)
        }
    }

    /**
     * Verified IPVIO TV skip command (`/api/ctl?c=skip&v=-30|-10|10|30` — NO '+' prefix!).
     * Coalesces rapid consecutive taps within ~250ms while updating the scrubber instantaneously.
     */
    fun skipSeconds(deltaSec: Int) {
        if (deltaSec == 0) return
        val st = _uiState.value
        if (!st.isConnected) {
            _uiState.update { it.copy(activeTab = AppTab.CONNECT) }
            return
        }
        // Optimistic UI update on VOD timeline
        if (st.playback.active && !st.playback.live && st.playback.durSec > 0) {
            val nextPos = (st.playback.posSec + deltaSec).coerceIn(0L, st.playback.durSec)
            _uiState.update { it.copy(playback = it.playback.copy(posSec = nextPos)) }
        }
        pendingSkipDelta += deltaSec
        skipCoalesceJob?.cancel()
        skipCoalesceJob = viewModelScope.launch {
            delay(250L)
            val totalDelta = pendingSkipDelta
            pendingSkipDelta = 0
            if (totalDelta != 0) {
                // Note: totalDelta.toString() produces "-30", "-10", "10", "30" without a leading '+'
                control("skip", totalDelta.toString())
            }
        }
    }

    fun control(cmd: String, value: String = "") {
        if (!_uiState.value.isConnected) {
            _uiState.update { it.copy(activeTab = AppTab.CONNECT) }
            return
        }
        viewModelScope.launch {
            api.control(cmd, value)
            delay(160)
            (api.getState() as? ApiResult.Success)?.let { r ->
                _uiState.update { it.copy(playback = r.data, latencyMs = r.latencyMs) }
                syncQuickRemoteNotification(force = false)
            }
        }
    }

    fun onHardwareVolumeKey(volumeUp: Boolean): Boolean {
        val st = _uiState.value
        if (!st.isConnected || !st.hardwareVolumeControl) return false
        // Verified IPVIO volume command: c=vol & v=1 or -1 (no '+' prefix)
        control("vol", if (volumeUp) "1" else "-1")
        return true
    }

    fun setSleepTimer(minutes: Int) {
        if (minutes <= 0) {
            setSleepTimerSeconds(0)
        } else {
            setSleepTimerSeconds(minutes * 60)
        }
    }

    fun setSleepTimerSeconds(seconds: Int) {
        sleepJob?.cancel()
        val app = getApplication<Application>()
        if (seconds <= 0) {
            com.ipvio.remote.pro.notifications.SleepTimerReceiver.cancel(app)
            viewModelScope.launch { store.setSleepTargetEpochMs(0L) }
            _uiState.update { it.copy(sleepMinutesLeft = 0, sleepTotalMinutes = 0) }
            IpvioNotificationHelper.cancelSleepTimerNotification(app)
            flashStatus("تم إلغاء مؤقت النوم", "Sleep timer cancelled")
            return
        }
        val targetMs = System.currentTimeMillis() + seconds * 1000L
        com.ipvio.remote.pro.notifications.SleepTimerReceiver.schedule(app, targetMs)
        viewModelScope.launch { store.setSleepTargetEpochMs(targetMs) }
        val totalMin = ((seconds + 59) / 60).coerceAtLeast(1)
        _uiState.update { it.copy(sleepMinutesLeft = totalMin, sleepTotalMinutes = totalMin) }
        flashStatus("مؤقت النوم بعد $totalMin دقيقة", "Sleep timer set for $totalMin min")
        sleepJob = viewModelScope.launch {
            while (isActive) {
                val remMs = targetMs - System.currentTimeMillis()
                if (remMs <= 0L) break
                val remMin = ((remMs + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
                _uiState.update { it.copy(sleepMinutesLeft = remMin) }
                if (_uiState.value.smartAlertsNotif) {
                    IpvioNotificationHelper.updateSleepTimerNotification(
                        context = app,
                        device = _uiState.value.currentDevice,
                        minutesLeft = remMin,
                        totalMinutes = totalMin,
                        isAr = _uiState.value.isAr
                    )
                }
                delay(minOf(remMs, 30_000L))
            }
            com.ipvio.remote.pro.notifications.SleepTimerReceiver.cancel(app)
            store.setSleepTargetEpochMs(0L)
            _uiState.update { it.copy(sleepMinutesLeft = 0, sleepTotalMinutes = 0) }
            api.control("stop")
            if (_uiState.value.smartAlertsNotif) {
                IpvioNotificationHelper.notifySleepTimerFinished(app, _uiState.value.isAr)
            } else {
                IpvioNotificationHelper.cancelSleepTimerNotification(app)
            }
            flashStatus("انتهى مؤقت النوم وتم إيقاف البث", "Sleep timer finished — playback stopped")
        }
    }

    // Colour keys
    fun loadColourKeys() {
        if (!_uiState.value.isConnected) return
        viewModelScope.launch {
            (api.getColourKeys() as? ApiResult.Success)?.let { r ->
                _uiState.update { it.copy(colourKeys = r.data) }
            }
        }
    }

    fun assignColourKey(colourIndex: Int, hold: Boolean, wireValue: String) {
        val slot = (colourIndex * 2) + if (hold) 1 else 0
        viewModelScope.launch {
            when (api.setColourKey(slot, wireValue)) {
                is ApiResult.Success -> {
                    loadColourKeys()
                    flashStatus("تم تحديث وظيفة الزر الملون", "Colour button updated")
                }
                else -> flashError("تعذر حفظ الزر الملون", "Failed to save colour button")
            }
        }
    }

    // Playlists & Primary Playlist
    fun loadPlaylists() {
        if (!_uiState.value.isConnected) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPlaylists = true) }
            when (val r = api.getPlaylists()) {
                is ApiResult.Success -> {
                    val curDev = _uiState.value.currentDevice
                    val activePl = r.data.firstOrNull { it.active }
                    if (curDev != null && curDev.primaryPlaylistIndex < 0 && activePl != null) {
                        store.setPrimaryPlaylist(curDev.id, activePl.index, activePl.host)
                    }
                    _uiState.update { it.copy(playlists = r.data, isLoadingPlaylists = false) }
                }
                else -> _uiState.update { it.copy(isLoadingPlaylists = false) }
            }
        }
    }

    fun switchPlaylist(index: Int) {
        viewModelScope.launch {
            if (api.setMainPlaylist(index) is ApiResult.Success) {
                delay(400)
                loadPlaylists()
                loadBrowseHome()
                loadManagedCategories(_uiState.value.managedArea, silent = true)
                flashStatus("تم تفعيل القائمة على التلفزيون", "Playlist switched on TV")
            }
        }
    }

    fun pinAsPrimaryPlaylist(item: PlaylistItem) {
        val dev = _uiState.value.currentDevice ?: return
        viewModelScope.launch {
            store.setPrimaryPlaylist(dev.id, item.index, item.host)
            _uiState.update { it.copy(primaryPlaylistIndex = item.index, primaryPlaylistHost = item.host) }
            flashStatus("★ تم تعيين «${item.name}» كقائمة أساسية", "★ '${item.name}' pinned as Primary")
        }
    }

    fun returnToPrimaryPlaylist() {
        val st = _uiState.value
        val target = st.playlists.firstOrNull {
            it.index == st.primaryPlaylistIndex ||
                (st.primaryPlaylistHost.isNotBlank() && it.host == st.primaryPlaylistHost)
        } ?: return
        switchPlaylist(target.index)
    }

    fun renamePlaylist(index: Int, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            if (api.renamePlaylist(index, newName) is ApiResult.Success) {
                delay(250)
                loadPlaylists()
                flashStatus("تم تغيير اسم القائمة", "Playlist renamed")
            }
        }
    }

    fun updateXtreamCreds(index: Int, server: String, user: String, pass: String) {
        viewModelScope.launch {
            if (api.updateXtreamCreds(index, server, user, pass) is ApiResult.Success) {
                delay(350)
                loadPlaylists()
                flashStatus("تم تحديث بيانات Xtream", "Xtream credentials updated")
            } else {
                flashError("تعذر تحديث بيانات Xtream", "Failed to update Xtream credentials")
            }
        }
    }

    fun deletePlaylist(index: Int) {
        viewModelScope.launch {
            if (api.deletePlaylist(index) is ApiResult.Success) {
                delay(350)
                loadPlaylists()
                flashStatus("تم حذف القائمة", "Playlist removed")
            }
        }
    }

    fun sendM3uPlaylist(url: String, name: String = "") {
        if (url.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingPlaylist = true) }
            val ok = api.sendM3uPlaylist(url, name) is ApiResult.Success
            _uiState.update { it.copy(isSendingPlaylist = false) }
            if (ok) {
                flashStatus("تم إرسال رابط M3U للتلفزيون", "M3U playlist sent to TV")
                delay(1100)
                loadPlaylists()
            } else flashError("تعذر إرسال رابط M3U", "Failed to send M3U playlist")
        }
    }

    fun sendXtreamPlaylist(host: String, user: String, pass: String, name: String = "") {
        if (host.isBlank() || user.isBlank() || pass.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingPlaylist = true) }
            val ok = api.sendXtreamPlaylist(host, user, pass, name) is ApiResult.Success
            _uiState.update { it.copy(isSendingPlaylist = false) }
            if (ok) {
                flashStatus("تم إرسال اشتراك Xtream للتلفزيون", "Xtream account sent to TV")
                delay(1100)
                loadPlaylists()
            } else flashError("تعذر إرسال بيانات Xtream", "Failed to send Xtream account")
        }
    }

    fun sendStalkerPlaylist(portal: String, mac: String, name: String = "") {
        if (portal.isBlank() || mac.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingPlaylist = true) }
            val ok = api.sendStalkerPlaylist(portal, mac, name) is ApiResult.Success
            _uiState.update { it.copy(isSendingPlaylist = false) }
            if (ok) {
                flashStatus("تم إرسال بوابة Stalker للتلفزيون", "Stalker portal sent to TV")
                delay(1100)
                loadPlaylists()
            } else flashError("تعذر إرسال بوابة Stalker", "Failed to send Stalker portal")
        }
    }

    // Search, EPG & Browse
    fun onSearchQueryChange(q: String) {
        _uiState.update { it.copy(searchQuery = q) }
        searchJob?.cancel()
        if (q.trim().length < 2) {
            _uiState.update { it.copy(searchResponse = SearchResponse(), progHits = emptyList(), isSearching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(280)
            if (_uiState.value.searchSection == SearchSection.EPG) {
                runEpgSearch(q.trim(), _uiState.value.epgUpcoming)
            } else {
                runGlobalSearch(q.trim())
            }
        }
    }

    fun setEpgUpcoming(upcoming: Boolean) {
        _uiState.update { it.copy(epgUpcoming = upcoming) }
        val q = _uiState.value.searchQuery.trim()
        if (q.length >= 2) {
            viewModelScope.launch { runEpgSearch(q, upcoming) }
        }
    }

    private suspend fun runGlobalSearch(q: String) {
        if (!_uiState.value.isConnected) return
        _uiState.update { it.copy(isSearching = true) }
        when (val r = api.search(q)) {
            is ApiResult.Success -> _uiState.update { it.copy(searchResponse = r.data, isSearching = r.data.loading) }
            else -> _uiState.update { it.copy(isSearching = false) }
        }
    }

    private suspend fun runEpgSearch(q: String, upcoming: Boolean) {
        if (!_uiState.value.isConnected) return
        _uiState.update { it.copy(isSearching = true) }
        when (val r = api.searchPrograms(q, upcoming)) {
            is ApiResult.Success -> _uiState.update { it.copy(progHits = r.data, isSearching = false) }
            else -> _uiState.update { it.copy(isSearching = false) }
        }
    }

    fun selectSearchSection(section: SearchSection) {
        _uiState.update {
            it.copy(
                searchSection = section,
                selectedCategory = null,
                categoryItems = emptyList(),
                categoryNextCursor = null
            )
        }
        if (!_uiState.value.isConnected) return
        viewModelScope.launch {
            when (section) {
                SearchSection.HOME -> loadBrowseHome()
                SearchSection.LIVE -> {
                    if (_uiState.value.liveCategories.isEmpty()) {
                        (api.getLiveCategories() as? ApiResult.Success)?.let { r ->
                            _uiState.update { it.copy(liveCategories = r.data) }
                        }
                    }
                }
                SearchSection.MOVIES -> {
                    (api.browseCategories("m") as? ApiResult.Success)?.let { r ->
                        _uiState.update { it.copy(browseCategories = r.data) }
                    }
                }
                SearchSection.SERIES -> {
                    (api.browseCategories("s") as? ApiResult.Success)?.let { r ->
                        _uiState.update { it.copy(browseCategories = r.data) }
                    }
                }
                SearchSection.EPG -> {
                    val q = _uiState.value.searchQuery.trim()
                    if (q.length >= 2) runEpgSearch(q, _uiState.value.epgUpcoming)
                }
                SearchSection.SPORT -> {
                    loadSports(_uiState.value.sportFilter)
                    if (_uiState.value.sportLeagues.isEmpty()) loadSportLeagues()
                }
            }
        }
    }

    fun loadBrowseHome() {
        if (!_uiState.value.isConnected) return
        viewModelScope.launch {
            val resumeDef = async { api.getResume() }
            val favsDef = async { api.getFavorites() }
            val liveCatsDef = async { api.getLiveCategories() }
            val movieCatsDef = async { api.browseCategories("m") }

            val resume = (resumeDef.await() as? ApiResult.Success)?.data
            val favs = (favsDef.await() as? ApiResult.Success)?.data
            val liveCats = (liveCatsDef.await() as? ApiResult.Success)?.data
            val movieCats = (movieCatsDef.await() as? ApiResult.Success)?.data

            _uiState.update {
                it.copy(
                    resumeItems = resume ?: it.resumeItems,
                    favoriteChannels = favs ?: it.favoriteChannels,
                    liveCategories = liveCats ?: it.liveCategories,
                    browseCategories = if (it.searchSection == SearchSection.HOME || it.searchSection == SearchSection.MOVIES) {
                        movieCats ?: it.browseCategories
                    } else it.browseCategories
                )
            }
        }
    }

    fun openCategory(kind: String, group: String) {
        if (!_uiState.value.isConnected) return
        _uiState.update {
            it.copy(
                selectedCategory = group,
                selectedCategoryKind = kind,
                categoryItems = emptyList(),
                categoryNextCursor = null,
                isLoadingCategory = true
            )
        }
        viewModelScope.launch {
            if (kind == "l") {
                when (val r = api.getChannels(group)) {
                    is ApiResult.Success -> _uiState.update { it.copy(categoryItems = r.data, isLoadingCategory = false) }
                    else -> _uiState.update { it.copy(isLoadingCategory = false) }
                }
            } else {
                when (val r = api.browsePage(kind, group)) {
                    is ApiResult.Success -> _uiState.update {
                        it.copy(categoryItems = r.data.first, categoryNextCursor = r.data.second, isLoadingCategory = false)
                    }
                    else -> _uiState.update { it.copy(isLoadingCategory = false) }
                }
            }
        }
    }

    fun loadMoreCategory() {
        val st = _uiState.value
        val group = st.selectedCategory ?: return
        val cursor = st.categoryNextCursor ?: return
        if (st.isLoadingCategory || st.selectedCategoryKind == "l") return
        _uiState.update { it.copy(isLoadingCategory = true) }
        viewModelScope.launch {
            when (val r = api.browsePage(st.selectedCategoryKind, group, cursor)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        categoryItems = it.categoryItems + r.data.first,
                        categoryNextCursor = r.data.second,
                        isLoadingCategory = false
                    )
                }
                else -> _uiState.update { it.copy(isLoadingCategory = false) }
            }
        }
    }

    fun closeCategory() = _uiState.update {
        it.copy(selectedCategory = null, categoryItems = emptyList(), categoryNextCursor = null)
    }

    fun openMediaInfo(item: MediaItem) {
        if (item.kind == "l") {
            playMedia(item.id)
            return
        }
        _uiState.update {
            it.copy(
                selectedMediaItem = item,
                selectedInfo = null,
                seriesEpisodes = emptyList(),
                isLoadingInfo = true
            )
        }
        viewModelScope.launch {
            val infoDef = async { api.getInfo(item.id) }
            val epsDef = if (item.kind == "s") async { api.getEpisodes(item.id) } else null
            val info = (infoDef.await() as? ApiResult.Success)?.data
            val eps = (epsDef?.await() as? ApiResult.Success)?.data.orEmpty()
            _uiState.update {
                it.copy(
                    selectedInfo = info ?: MediaInfo(
                        id = item.id,
                        title = item.title,
                        kind = item.kind,
                        year = item.year,
                        poster = item.poster,
                        rating = item.rating
                    ),
                    seriesEpisodes = eps,
                    isLoadingInfo = false
                )
            }
        }
    }

    fun closeMediaInfo() = _uiState.update {
        it.copy(selectedMediaItem = null, selectedInfo = null, seriesEpisodes = emptyList(), isLoadingInfo = false)
    }

    fun playMedia(id: String, season: Int = 0, episode: Int = 0) {
        if (!_uiState.value.isConnected) return
        viewModelScope.launch {
            if (api.play(id, season, episode) is ApiResult.Success) {
                flashStatus("▶ بدأ التشغيل على التلفزيون", "▶ Playing on TV")
                delay(320)
                (api.getState() as? ApiResult.Success)?.let { r ->
                    _uiState.update { it.copy(playback = r.data, latencyMs = r.latencyMs) }
                    syncQuickRemoteNotification(force = true)
                }
            }
        }
    }

    fun toggleFav(id: String) {
        viewModelScope.launch {
            when (val r = api.toggleFavorite(id)) {
                is ApiResult.Success -> {
                    val isFav = r.data
                    _uiState.update { st ->
                        st.copy(
                            categoryItems = st.categoryItems.map { if (it.id == id) it.copy(fav = isFav) else it },
                            searchResponse = st.searchResponse.copy(
                                movies = st.searchResponse.movies.map { if (it.id == id) it.copy(fav = isFav) else it },
                                series = st.searchResponse.series.map { if (it.id == id) it.copy(fav = isFav) else it },
                                live = st.searchResponse.live.map { if (it.id == id) it.copy(fav = isFav) else it }
                            )
                        )
                    }
                    (api.getFavorites() as? ApiResult.Success)?.let { f ->
                        _uiState.update { it.copy(favoriteChannels = f.data) }
                    }
                }
                else -> {}
            }
        }
    }

    // Sports Hub & Leagues/Teams (wire filters: "today", "live", "fav", "mine")
    fun loadSports(filter: String = _uiState.value.sportFilter) {
        if (!_uiState.value.isConnected) return
        _uiState.update { it.copy(sportFilter = filter, isLoadingSports = true) }
        viewModelScope.launch {
            when (val r = api.getSports(filter)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(sportOff = r.data.first, sportGames = r.data.second, isLoadingSports = false)
                }
                else -> _uiState.update { it.copy(isLoadingSports = false) }
            }
        }
    }

    fun watchSport(key: String) {
        viewModelScope.launch {
            when (val r = api.watchSport(key)) {
                is ApiResult.Success -> {
                    if (r.data != null) flashStatus("▶ جاري تشغيل ${r.data}", "▶ Tuning to ${r.data}")
                    else flashError("لم يتم العثور على قناة مطابقة للمباراة", "No matching channel found")
                }
                else -> flashError("تعذر تشغيل المباراة", "Failed to start match")
            }
        }
    }

    fun togglePinSport(key: String) {
        viewModelScope.launch {
            (api.togglePinSport(key) as? ApiResult.Success)?.let { r ->
                _uiState.update { st ->
                    st.copy(sportGames = st.sportGames.map { if (it.key == key) it.copy(pinned = r.data) else it })
                }
                if (r.data) {
                    flashStatus("📌 تم تثبيت المباراة وستصلك إشعارات انطلاقها", "📌 Match pinned — kickoff alert enabled")
                }
            }
        }
    }

    fun loadSportLeagues() {
        if (!_uiState.value.isConnected) return
        viewModelScope.launch {
            (api.getSportLeagues() as? ApiResult.Success)?.let { r ->
                _uiState.update { it.copy(sportLeagues = r.data) }
            }
        }
    }

    fun loadSportTeams(leaguePath: String) {
        _uiState.update { it.copy(selectedLeaguePath = leaguePath, sportTeams = emptyList()) }
        viewModelScope.launch {
            (api.getSportTeams(leaguePath) as? ApiResult.Success)?.let { r ->
                _uiState.update { it.copy(sportTeams = r.data) }
            }
        }
    }

    fun toggleSportTeamFav(teamId: String) {
        val lp = _uiState.value.selectedLeaguePath ?: return
        viewModelScope.launch {
            (api.toggleSportTeamFav(lp, teamId) as? ApiResult.Success)?.let { r ->
                _uiState.update { st ->
                    st.copy(sportTeams = st.sportTeams.map { if (it.id == teamId) it.copy(fav = r.data) else it })
                }
            }
        }
    }

    // TV Languages, Managed Categories ("live" | "movie" | "series"), and Adult Filter
    fun loadTvLanguages() {
        if (!_uiState.value.isConnected) return
        viewModelScope.launch {
            (api.getTvLanguages() as? ApiResult.Success)?.let { r ->
                _uiState.update { it.copy(tvLangs = r.data) }
            }
        }
    }

    fun setTvLanguage(langCode: String) {
        viewModelScope.launch {
            if (api.setTvLanguage(langCode) is ApiResult.Success) {
                _uiState.update { it.copy(tvLangs = it.tvLangs.copy(current = langCode)) }
                flashStatus("تم تغيير لغة التلفزيون", "TV language updated")
            }
        }
    }

    /**
     * Loads managed categories for `area` ("live", "movie", or "series").
     * When `silent = true`, refreshes in-place without collapsing the UI list or resetting scroll position!
     */
    fun loadManagedCategories(area: String = _uiState.value.managedArea, silent: Boolean = false) {
        if (!_uiState.value.isConnected) return
        // Normalize any legacy "movies" or short codes to exact IPVIO TV wire areas: "live", "movie", "series"
        val wireArea = when (area) {
            "movies", "m", "movie" -> "movie"
            "s", "series" -> "series"
            else -> "live"
        }
        val areaChanged = _uiState.value.managedArea != wireArea
        _uiState.update {
            it.copy(
                managedArea = wireArea,
                managedCategories = if (areaChanged && !silent) emptyList() else it.managedCategories,
                isLoadingManagedCats = if (silent) false else (areaChanged || it.managedCategories.isEmpty())
            )
        }
        viewModelScope.launch {
            when (val r = api.getManagedCategories(wireArea)) {
                is ApiResult.Success -> {
                    if (_uiState.value.managedArea == wireArea) {
                        _uiState.update {
                            it.copy(managedCategories = r.data, isLoadingManagedCats = false)
                        }
                    }
                }
                else -> _uiState.update { it.copy(isLoadingManagedCats = false) }
            }
        }
    }

    fun toggleCategoryHidden(cat: ManagedCategory) {
        val area = _uiState.value.managedArea
        val nextHidden = !cat.hidden
        // Instant optimistic update — zero flicker or scroll jump!
        _uiState.update { st ->
            st.copy(
                managedCategories = st.managedCategories.map {
                    if (it.group == cat.group && it.isGenre == cat.isGenre) it.copy(hidden = nextHidden) else it
                }
            )
        }
        viewModelScope.launch {
            if (api.setCategoryHidden(area, cat.group, nextHidden) is ApiResult.Success) {
                delay(150)
                loadManagedCategories(area, silent = true)
            } else {
                flashError("تعذر تحديث إخفاء التصنيف", "Failed to toggle category visibility")
                loadManagedCategories(area, silent = true)
            }
        }
    }

    /** Sequentially hides or shows a batch of category groups with polite 100ms spacing. */
    fun batchSetCategoriesHidden(area: String, groups: List<String>, hidden: Boolean) {
        if (groups.isEmpty()) return
        val groupSet = groups.toSet()
        _uiState.update { st ->
            if (st.managedArea != area) st
            else st.copy(
                managedCategories = st.managedCategories.map {
                    if (it.group in groupSet) it.copy(hidden = hidden) else it
                }
            )
        }
        viewModelScope.launch {
            var updated = 0
            for (g in groups) {
                if (api.setCategoryHidden(area, g, hidden) is ApiResult.Success) {
                    updated++
                }
                delay(100L)
            }
            loadManagedCategories(area, silent = true)
            flashStatus(
                if (hidden) "تم إخفاء $updated تصنيف" else "تم إظهار $updated تصنيف",
                if (hidden) "Hidden $updated categories" else "Shown $updated categories"
            )
        }
    }

    /** Saves current TV favorite channel IDs and hidden categories ("live", "movie", "series") locally. */
    fun saveLocalSnapshot() {
        val dev = _uiState.value.currentDevice ?: return
        if (!_uiState.value.isConnected || _uiState.value.isRunningSnapshot) return
        _uiState.update { it.copy(isRunningSnapshot = true) }
        viewModelScope.launch {
            runCatching {
                val favIds = (api.getFavorites() as? ApiResult.Success)?.data
                    ?.map { it.id }?.filter { it.isNotBlank() }.orEmpty()
                val hiddenLive = (api.getManagedCategories("live") as? ApiResult.Success)?.data
                    ?.filter { it.hidden }?.map { it.group }.orEmpty()
                val hiddenMovie = (api.getManagedCategories("movie") as? ApiResult.Success)?.data
                    ?.filter { it.hidden }?.map { it.group }.orEmpty()
                val hiddenSeries = (api.getManagedCategories("series") as? ApiResult.Success)?.data
                    ?.filter { it.hidden }?.map { it.group }.orEmpty()

                store.saveDeviceSnapshot(
                    dev.id,
                    DeviceSnapshot(
                        savedAtMs = System.currentTimeMillis(),
                        favIds = favIds,
                        hiddenLive = hiddenLive,
                        hiddenMovie = hiddenMovie,
                        hiddenSeries = hiddenSeries
                    )
                )
                val totalHidden = hiddenLive.size + hiddenMovie.size + hiddenSeries.size
                _uiState.update { it.copy(hasDeviceSnapshot = true, isRunningSnapshot = false) }
                flashStatus(
                    "تم حفظ اللقطة (${favIds.size} مفضلة، $totalHidden مخفي)",
                    "Snapshot saved (${favIds.size} favs, $totalHidden hidden)"
                )
            }.onFailure {
                _uiState.update { it.copy(isRunningSnapshot = false) }
                flashError("تعذر حفظ اللقطة", "Failed to save snapshot")
            }
        }
    }

    /** Restores missing favorites and hidden-category flags from the saved device snapshot. */
    fun restoreLocalSnapshot() {
        val dev = _uiState.value.currentDevice ?: return
        if (!_uiState.value.isConnected || _uiState.value.isRunningSnapshot) return
        _uiState.update { it.copy(isRunningSnapshot = true) }
        viewModelScope.launch {
            val snap = store.getDeviceSnapshot(dev.id)
            if (snap == null) {
                _uiState.update { it.copy(hasDeviceSnapshot = false, isRunningSnapshot = false) }
                flashError("لا توجد لقطة محفوظة لهذا الجهاز", "No snapshot found for this TV")
                return@launch
            }
            var restoredCount = 0
            runCatching {
                val areas = listOf(
                    "live" to snap.hiddenLive.toSet(),
                    "movie" to snap.hiddenMovie.toSet(),
                    "series" to snap.hiddenSeries.toSet()
                )
                for ((area, targetHidden) in areas) {
                    val currentCats = (api.getManagedCategories(area) as? ApiResult.Success)?.data.orEmpty()
                    for (cat in currentCats) {
                        val shouldHide = cat.group in targetHidden
                        if (shouldHide && !cat.hidden) {
                            if (api.setCategoryHidden(area, cat.group, true) is ApiResult.Success) {
                                restoredCount++
                            }
                            delay(100L)
                        }
                    }
                }

                val currentFavs = (api.getFavorites() as? ApiResult.Success)?.data
                    ?.map { it.id }?.toSet().orEmpty()
                for (favId in snap.favIds) {
                    if (favId !in currentFavs) {
                        if (api.toggleFavorite(favId) is ApiResult.Success) {
                            restoredCount++
                        }
                        delay(100L)
                    }
                }
            }
            loadManagedCategories(_uiState.value.managedArea, silent = true)
            loadBrowseHome()
            _uiState.update { it.copy(isRunningSnapshot = false) }
            flashStatus(
                "تمت استعادة $restoredCount عنصر من اللقطة",
                "Restored $restoredCount items from snapshot"
            )
        }
    }

    fun toggleCategoryFav(cat: ManagedCategory) {
        val area = _uiState.value.managedArea
        if (cat.isGenre || area != "live") return
        val nextFav = !cat.fav
        _uiState.update { st ->
            st.copy(
                managedCategories = st.managedCategories.map {
                    if (it.group == cat.group && !it.isGenre) it.copy(fav = nextFav) else it
                }
            )
        }
        viewModelScope.launch {
            if (api.toggleCategoryFav(cat.group) is ApiResult.Success) {
                delay(150)
                loadManagedCategories(area, silent = true)
            } else {
                loadManagedCategories(area, silent = true)
            }
        }
    }

    fun moveCategory(cat: ManagedCategory, dir: String) {
        val area = _uiState.value.managedArea
        // Optimistic neighbor swap within same section (genre vs non-genre)
        _uiState.update { st ->
            val list = st.managedCategories.toMutableList()
            val idx = list.indexOfFirst { it.group == cat.group && it.isGenre == cat.isGenre }
            if (idx >= 0) {
                val targetIdx = if (dir == "up") idx - 1 else idx + 1
                if (targetIdx in list.indices && list[targetIdx].isGenre == cat.isGenre) {
                    val tmp = list[idx]
                    list[idx] = list[targetIdx]
                    list[targetIdx] = tmp
                }
            }
            st.copy(managedCategories = list)
        }
        viewModelScope.launch {
            if (api.moveCategory(area, cat.group, dir) is ApiResult.Success) {
                delay(150)
                loadManagedCategories(area, silent = true)
            } else {
                loadManagedCategories(area, silent = true)
            }
        }
    }

    fun loadAdultState() {
        if (!_uiState.value.isConnected) return
        viewModelScope.launch {
            (api.getAdultState() as? ApiResult.Success)?.let { r ->
                _uiState.update { it.copy(adultState = r.data) }
            }
        }
    }

    fun setAdultHidden(hide: Boolean, pin: String = "") {
        viewModelScope.launch {
            when (val r = api.setAdultHidden(hide, pin)) {
                is ApiResult.Success -> {
                    if (r.data) {
                        loadAdultState()
                        flashStatus("تم تحديث إعداد المحتوى العائلي", "Parental setting updated")
                    } else {
                        flashError("رمز الرقابة الأبوية غير صحيح", "Wrong parental PIN")
                    }
                }
                else -> flashError("تعذر تحديث إعداد الرقابة", "Failed to update parental filter")
            }
        }
    }
}
