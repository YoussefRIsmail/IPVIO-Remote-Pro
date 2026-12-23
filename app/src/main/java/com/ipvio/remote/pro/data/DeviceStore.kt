package com.ipvio.remote.pro.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ipvio.remote.pro.ui.theme.AppThemeId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "ipvio_remote_pro_prefs")

data class DeviceSnapshot(
    val savedAtMs: Long = 0L,
    val favIds: List<String> = emptyList(),
    val hiddenLive: List<String> = emptyList(),
    val hiddenMovie: List<String> = emptyList(),
    val hiddenSeries: List<String> = emptyList()
)

data class StoredPrefs(
    val savedDevices: List<SavedDevice> = emptyList(),
    val lastDeviceId: String = "",
    val autoConnect: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val keepScreenOn: Boolean = true,
    val hardwareVolumeControl: Boolean = false,
    val touchpadMode: Boolean = false,
    val quickRemoteNotif: Boolean = true,
    val smartAlertsNotif: Boolean = true,
    val sleepTargetEpochMs: Long = 0L,
    val themeId: AppThemeId = AppThemeId.IPVIO_NAVY,
    val appLanguage: AppLanguage = AppLanguage.AR,
    val searchViewMode: SearchViewMode = SearchViewMode.GRID
)

class DeviceStore(private val context: Context) {

    private object Keys {
        val SAVED_DEVICES = stringPreferencesKey("saved_devices_json")
        val LAST_DEVICE_ID = stringPreferencesKey("last_device_id")
        val AUTO_CONNECT = booleanPreferencesKey("auto_connect")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val HW_VOLUME = booleanPreferencesKey("hw_volume_control")
        val TOUCHPAD_MODE = booleanPreferencesKey("touchpad_mode")
        val QUICK_REMOTE_NOTIF = booleanPreferencesKey("quick_remote_notif")
        val SMART_ALERTS_NOTIF = booleanPreferencesKey("smart_alerts_notif")
        val SLEEP_TARGET_MS = androidx.datastore.preferences.core.longPreferencesKey("sleep_target_epoch_ms")
        val THEME_ID = stringPreferencesKey("theme_id")
        val APP_LANG = stringPreferencesKey("app_lang")
        val SEARCH_VIEW = stringPreferencesKey("search_view_mode")
        val DEVICE_SNAPSHOTS = stringPreferencesKey("device_snapshots_json")
    }

    val prefsFlow: Flow<StoredPrefs> = context.dataStore.data.map { p ->
        val devices = parseDevices(p[Keys.SAVED_DEVICES])
        val viewMode = if (p[Keys.SEARCH_VIEW] == "LIST") SearchViewMode.LIST else SearchViewMode.GRID
        StoredPrefs(
            savedDevices = devices,
            lastDeviceId = p[Keys.LAST_DEVICE_ID].orEmpty(),
            autoConnect = p[Keys.AUTO_CONNECT] ?: true,
            hapticsEnabled = p[Keys.HAPTICS] ?: true,
            keepScreenOn = p[Keys.KEEP_SCREEN_ON] ?: true,
            hardwareVolumeControl = p[Keys.HW_VOLUME] ?: false,
            touchpadMode = p[Keys.TOUCHPAD_MODE] ?: false,
            quickRemoteNotif = p[Keys.QUICK_REMOTE_NOTIF] ?: true,
            smartAlertsNotif = p[Keys.SMART_ALERTS_NOTIF] ?: true,
            sleepTargetEpochMs = p[Keys.SLEEP_TARGET_MS] ?: 0L,
            themeId = AppThemeId.fromId(p[Keys.THEME_ID]),
            appLanguage = AppLanguage.fromCode(p[Keys.APP_LANG]),
            searchViewMode = viewMode
        )
    }

    suspend fun saveDevice(device: SavedDevice) {
        context.dataStore.edit { p ->
            val current = parseDevices(p[Keys.SAVED_DEVICES]).toMutableList()
            val idx = current.indexOfFirst { it.id == device.id }
            val merged = if (idx >= 0) {
                val old = current[idx]
                device.copy(
                    name = device.name.ifBlank { old.name },
                    primaryPlaylistIndex = if (device.primaryPlaylistIndex >= 0) device.primaryPlaylistIndex else old.primaryPlaylistIndex,
                    primaryPlaylistHost = device.primaryPlaylistHost.ifBlank { old.primaryPlaylistHost },
                    lastConnectedMs = System.currentTimeMillis()
                ).also { current.removeAt(idx) }
            } else {
                device.copy(lastConnectedMs = System.currentTimeMillis())
            }
            current.add(0, merged)
            p[Keys.SAVED_DEVICES] = encodeDevices(current.take(12))
            p[Keys.LAST_DEVICE_ID] = merged.id
        }
    }

    suspend fun setPrimaryPlaylist(deviceId: String, playlistIndex: Int, playlistHost: String) {
        context.dataStore.edit { p ->
            val updated = parseDevices(p[Keys.SAVED_DEVICES]).map {
                if (it.id == deviceId) {
                    it.copy(primaryPlaylistIndex = playlistIndex, primaryPlaylistHost = playlistHost)
                } else it
            }
            p[Keys.SAVED_DEVICES] = encodeDevices(updated)
        }
    }

    suspend fun removeDevice(deviceId: String) {
        context.dataStore.edit { p ->
            val filtered = parseDevices(p[Keys.SAVED_DEVICES]).filterNot { it.id == deviceId }
            p[Keys.SAVED_DEVICES] = encodeDevices(filtered)
            if (p[Keys.LAST_DEVICE_ID] == deviceId) {
                p[Keys.LAST_DEVICE_ID] = filtered.firstOrNull()?.id.orEmpty()
            }
        }
    }

    suspend fun setAutoConnect(v: Boolean) = context.dataStore.edit { it[Keys.AUTO_CONNECT] = v }
    suspend fun setHaptics(v: Boolean) = context.dataStore.edit { it[Keys.HAPTICS] = v }
    suspend fun setKeepScreenOn(v: Boolean) = context.dataStore.edit { it[Keys.KEEP_SCREEN_ON] = v }
    suspend fun setHardwareVolume(v: Boolean) = context.dataStore.edit { it[Keys.HW_VOLUME] = v }
    suspend fun setTouchpadMode(v: Boolean) = context.dataStore.edit { it[Keys.TOUCHPAD_MODE] = v }
    suspend fun setQuickRemoteNotif(v: Boolean) = context.dataStore.edit { it[Keys.QUICK_REMOTE_NOTIF] = v }
    suspend fun setSmartAlertsNotif(v: Boolean) = context.dataStore.edit { it[Keys.SMART_ALERTS_NOTIF] = v }
    suspend fun setSleepTargetEpochMs(v: Long) = context.dataStore.edit { it[Keys.SLEEP_TARGET_MS] = v }
    suspend fun setTheme(theme: AppThemeId) = context.dataStore.edit { it[Keys.THEME_ID] = theme.id }
    suspend fun setAppLanguage(lang: AppLanguage) = context.dataStore.edit { it[Keys.APP_LANG] = lang.code }
    suspend fun setSearchViewMode(mode: SearchViewMode) = context.dataStore.edit { it[Keys.SEARCH_VIEW] = mode.name }

    /** Exports app settings as versioned JSON (schemaVersion = 1), excluding PINs by default. */
    fun exportSettingsJson(prefs: StoredPrefs, includePins: Boolean = false): String {
        val devs = JSONArray()
        for (d in prefs.savedDevices) {
            devs.put(
                JSONObject()
                    .put("host", d.host)
                    .put("port", d.port)
                    .put("code", if (includePins) d.code else "")
                    .put("name", d.name)
                    .put("primaryIndex", d.primaryPlaylistIndex)
                    .put("primaryHost", d.primaryPlaylistHost)
                    .put("lastMs", d.lastConnectedMs)
            )
        }
        return JSONObject()
            .put("schemaVersion", 1)
            .put("app", "com.ipvio.remote.pro")
            .put("lastDeviceId", prefs.lastDeviceId)
            .put("autoConnect", prefs.autoConnect)
            .put("hapticsEnabled", prefs.hapticsEnabled)
            .put("keepScreenOn", prefs.keepScreenOn)
            .put("hardwareVolumeControl", prefs.hardwareVolumeControl)
            .put("touchpadMode", prefs.touchpadMode)
            .put("quickRemoteNotif", prefs.quickRemoteNotif)
            .put("smartAlertsNotif", prefs.smartAlertsNotif)
            .put("themeId", prefs.themeId.id)
            .put("appLanguage", prefs.appLanguage.code)
            .put("searchViewMode", prefs.searchViewMode.name)
            .put("savedDevices", devs)
            .toString(2)
    }

    /** Imports versioned settings JSON exported by [exportSettingsJson]. */
    suspend fun importSettingsJson(raw: String): Result<Int> = runCatching {
        val o = JSONObject(raw)
        val version = o.optInt("schemaVersion", 0)
        require(version == 1) { "Unsupported backup schemaVersion=$version" }
        val importedDevices = parseDevices(o.optJSONArray("savedDevices")?.toString())
        context.dataStore.edit { p ->
            if (o.has("autoConnect")) p[Keys.AUTO_CONNECT] = o.optBoolean("autoConnect", true)
            if (o.has("hapticsEnabled")) p[Keys.HAPTICS] = o.optBoolean("hapticsEnabled", true)
            if (o.has("keepScreenOn")) p[Keys.KEEP_SCREEN_ON] = o.optBoolean("keepScreenOn", true)
            if (o.has("hardwareVolumeControl")) p[Keys.HW_VOLUME] = o.optBoolean("hardwareVolumeControl", false)
            if (o.has("touchpadMode")) p[Keys.TOUCHPAD_MODE] = o.optBoolean("touchpadMode", false)
            if (o.has("quickRemoteNotif")) p[Keys.QUICK_REMOTE_NOTIF] = o.optBoolean("quickRemoteNotif", true)
            if (o.has("smartAlertsNotif")) p[Keys.SMART_ALERTS_NOTIF] = o.optBoolean("smartAlertsNotif", true)
            if (o.has("themeId")) p[Keys.THEME_ID] = AppThemeId.fromId(o.optString("themeId")).id
            if (o.has("appLanguage")) p[Keys.APP_LANG] = AppLanguage.fromCode(o.optString("appLanguage")).code
            if (o.has("searchViewMode")) {
                p[Keys.SEARCH_VIEW] = if (o.optString("searchViewMode") == "LIST") "LIST" else "GRID"
            }
            if (importedDevices.isNotEmpty()) {
                val existing = parseDevices(p[Keys.SAVED_DEVICES]).associateBy { it.id }
                val merged = importedDevices.map { inc ->
                    if (inc.code.isBlank()) inc.copy(code = existing[inc.id]?.code.orEmpty()) else inc
                }
                p[Keys.SAVED_DEVICES] = encodeDevices(merged.take(12))
                val last = o.optString("lastDeviceId")
                if (last.isNotBlank()) p[Keys.LAST_DEVICE_ID] = last
            }
        }
        importedDevices.size
    }

    private fun parseDevices(raw: String?): List<SavedDevice> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val host = o.optString("host").trim()
                if (host.isEmpty()) return@mapNotNull null
                SavedDevice(
                    host = host,
                    port = o.optInt("port", 8765),
                    code = o.optString("code"),
                    name = o.optString("name", "IPVIO Stream TV"),
                    primaryPlaylistIndex = o.optInt("primaryIndex", -1),
                    primaryPlaylistHost = o.optString("primaryHost", ""),
                    lastConnectedMs = o.optLong("lastMs", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeDevices(list: List<SavedDevice>): String {
        val arr = JSONArray()
        for (d in list) {
            arr.put(
                JSONObject()
                    .put("host", d.host)
                    .put("port", d.port)
                    .put("code", d.code)
                    .put("name", d.name)
                    .put("primaryIndex", d.primaryPlaylistIndex)
                    .put("primaryHost", d.primaryPlaylistHost)
                    .put("lastMs", d.lastConnectedMs)
            )
        }
        return arr.toString()
    }

    /** Saves a local favorites & hidden-categories snapshot keyed by deviceId (host:port). */
    suspend fun saveDeviceSnapshot(deviceId: String, snapshot: DeviceSnapshot) {
        if (deviceId.isBlank()) return
        context.dataStore.edit { p ->
            val root = runCatching {
                JSONObject(p[Keys.DEVICE_SNAPSHOTS].orEmpty().ifBlank { "{}" })
            }.getOrDefault(JSONObject())
            val obj = JSONObject()
                .put("savedAtMs", snapshot.savedAtMs)
                .put("favIds", JSONArray(snapshot.favIds))
                .put("hiddenLive", JSONArray(snapshot.hiddenLive))
                .put("hiddenMovie", JSONArray(snapshot.hiddenMovie))
                .put("hiddenSeries", JSONArray(snapshot.hiddenSeries))
            root.put(deviceId, obj)
            p[Keys.DEVICE_SNAPSHOTS] = root.toString()
        }
    }

    /** Loads the saved snapshot for [deviceId], or null if none exists yet. */
    suspend fun getDeviceSnapshot(deviceId: String): DeviceSnapshot? {
        if (deviceId.isBlank()) return null
        val prefs = context.dataStore.data.first()
        val raw = prefs[Keys.DEVICE_SNAPSHOTS].orEmpty()
        if (raw.isBlank()) return null
        return runCatching {
            val root = JSONObject(raw)
            val obj = root.optJSONObject(deviceId) ?: return@runCatching null
            fun listOf(key: String): List<String> {
                val arr = obj.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).mapNotNull { i ->
                    arr.optString(i).takeIf { it.isNotBlank() }
                }
            }
            DeviceSnapshot(
                savedAtMs = obj.optLong("savedAtMs", 0L),
                favIds = listOf("favIds"),
                hiddenLive = listOf("hiddenLive"),
                hiddenMovie = listOf("hiddenMovie"),
                hiddenSeries = listOf("hiddenSeries")
            )
        }.getOrNull()
    }
}
