package com.ipvio.remote.pro.data

import androidx.compose.runtime.Immutable

sealed class ApiResult<out T> {
    data class Success<T>(val data: T, val latencyMs: Long = 0L) : ApiResult<T>()
    data object WrongCode : ApiResult<Nothing>()
    data object Locked : ApiResult<Nothing>()
    data class Error(val message: String, val code: Int = 0) : ApiResult<Nothing>()
}

enum class AppLanguage(val code: String, val labelAr: String, val labelEn: String) {
    AR("ar", "العربية", "Arabic"),
    EN("en", "الإنجليزية", "English");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: AR
    }
}

enum class SearchViewMode {
    GRID,
    LIST
}

enum class RemoteKey(val wire: String) {
    UP("up"),
    DOWN("down"),
    LEFT("left"),
    RIGHT("right"),
    OK("ok"),
    BACK("back"),
    HOME("home"),
    MENU("menu"),
    PLAY_PAUSE("playpause"),
    VOL_UP("volup"),
    VOL_DOWN("voldown"),
    CH_UP("chup"),
    CH_DOWN("chdown"),
    MUTE("mute"),
    INFO("info"),
    RED("red"),
    GREEN("green"),
    YELLOW("yellow"),
    BLUE("blue"),
    LIVE("live"),
    GUIDE("guide"),
    MOVIES("movies"),
    SERIES("series"),
    SPORT("sport")
}

data class SavedDevice(
    val host: String,
    val port: Int = 8765,
    val code: String = "",
    val name: String = "IPVIO Stream TV",
    val primaryPlaylistIndex: Int = -1,
    val primaryPlaylistHost: String = "",
    val lastConnectedMs: Long = System.currentTimeMillis()
) {
    val id: String get() = "$host:$port"
}

data class DiscoveredDevice(
    val host: String,
    val port: Int = 8765,
    val latencyMs: Long = 1L,
    val viaMdns: Boolean = false,
    val name: String = "IPVIO Stream TV"
) {
    val id: String get() = "$host:$port"
}

data class ScanStatus(
    val progress: Float = 0f,
    val subnets: List<String> = emptyList(),
    val checkedHosts: Int = 0,
    val totalHosts: Int = 0,
    val openPortsFound: Int = 0,
    val wifiBound: Boolean = false,
    val lastDiag: String = ""
)

@Immutable
data class PlaybackState(
    val active: Boolean = false,
    val title: String = "",
    val playing: Boolean = false,
    val posSec: Long = 0L,
    val durSec: Long = 0L,
    val live: Boolean = false
)

@Immutable
data class ColourKeySlot(
    val value: String = "none",
    val label: String = ""
)

@Immutable
data class ColourKeysConfig(
    val red: Pair<ColourKeySlot, ColourKeySlot> = ColourKeySlot() to ColourKeySlot(),
    val green: Pair<ColourKeySlot, ColourKeySlot> = ColourKeySlot() to ColourKeySlot(),
    val yellow: Pair<ColourKeySlot, ColourKeySlot> = ColourKeySlot() to ColourKeySlot(),
    val blue: Pair<ColourKeySlot, ColourKeySlot> = ColourKeySlot() to ColourKeySlot()
) {
    fun slotPair(colourIndex: Int): Pair<ColourKeySlot, ColourKeySlot> = when (colourIndex) {
        0 -> red
        1 -> green
        2 -> yellow
        else -> blue
    }
}

data class ColourActionOption(
    val wire: String,
    val labelAr: String,
    val labelEn: String
)

object ColourKeyPresets {
    val ALL: List<ColourActionOption> = listOf(
        ColourActionOption("none", "غير معيّن", "Not set"),
        ColourActionOption("last", "آخر قناة", "Last channel"),
        ColourActionOption("cont", "متابعة المشاهدة", "Continue watching"),
        ColourActionOption("favs", "المفضلة", "Favorites"),
        ColourActionOption("mylist", "قائمتي", "My list"),
        ColourActionOption("hist", "السجل", "History"),
        ColourActionOption("guide", "دليل البرامج", "TV guide"),
        ColourActionOption("live", "بث مباشر", "Live TV"),
        ColourActionOption("movies", "أفلام", "Movies"),
        ColourActionOption("series", "مسلسلات", "Series"),
        ColourActionOption("home", "الرئيسية", "Home"),
        ColourActionOption("sport", "الرياضة", "Sports"),
        ColourActionOption("mute", "كتم الصوت", "Mute"),
        ColourActionOption("surprise", "فاجئني", "Surprise me"),
        ColourActionOption("cats:m", "تصنيفات الأفلام", "Movie categories"),
        ColourActionOption("cats:s", "تصنيفات المسلسلات", "Series categories")
    )

    fun labelFor(slot: ColourKeySlot, isAr: Boolean): String {
        if (slot.label.isNotBlank()) {
            val preset = ALL.firstOrNull { it.wire == slot.value }
            if (preset != null) return if (isAr) preset.labelAr else preset.labelEn
            return slot.label
        }
        val preset = ALL.firstOrNull { it.wire == slot.value }
        if (preset != null) return if (isAr) preset.labelAr else preset.labelEn
        if (slot.value.startsWith("ch:")) return if (isAr) "قناة مخصصة" else "Channel"
        if (slot.value.startsWith("cat:")) return slot.value.substringAfter('|', slot.value)
        return if (isAr) "غير معيّن" else "Not set"
    }
}

@Immutable
data class PlaylistItem(
    val index: Int,
    val name: String,
    val host: String = "",
    val active: Boolean = false,
    val isXtream: Boolean = false,
    val server: String = "",
    val user: String = ""
)

@Immutable
data class MediaItem(
    val id: String,
    val title: String,
    val year: Int = 0,
    val quality: String = "",
    val group: String = "",
    val poster: String = "",
    val rating: Double = 0.0,
    val fav: Boolean = false,
    val nowPlaying: String = "",
    val kind: String = "m" // "l" = live, "m" = movie, "s" = series
)

@Immutable
data class ResumeItem(
    val id: String,
    val title: String,
    val kind: String = "m",
    val season: Int = 0,
    val episode: Int = 0,
    val pct: Int = 0,
    val poster: String = ""
)

@Immutable
data class CategoryItem(
    val group: String,
    val count: Int = 0
)

@Immutable
data class ManagedCategory(
    val group: String,
    val count: Int = 0,
    val label: String = "",
    val hidden: Boolean = false,
    val fav: Boolean = false,
    val isGenre: Boolean = false
) {
    val displayName: String get() = label.ifBlank { group }
}

@Immutable
data class EpisodeItem(
    val season: Int,
    val episode: Int,
    val title: String
)

@Immutable
data class MediaInfo(
    val id: String,
    val title: String,
    val kind: String = "m",
    val year: Int = 0,
    val poster: String = "",
    val backdrop: String = "",
    val overview: String = "",
    val rating: Double = 0.0,
    val genres: List<String> = emptyList(),
    val runtime: Int = 0,
    val pct: Int = 0,
    val season: Int = 0,
    val episode: Int = 0
)

@Immutable
data class SearchResponse(
    val movies: List<MediaItem> = emptyList(),
    val series: List<MediaItem> = emptyList(),
    val live: List<MediaItem> = emptyList(),
    val loading: Boolean = false
) {
    val totalCount: Int get() = movies.size + series.size + live.size
}

@Immutable
data class ProgHit(
    val id: String,
    val channel: String,
    val title: String,
    val startSec: Long = 0L,
    val endSec: Long = 0L
)

@Immutable
data class SportGame(
    val key: String,
    val league: String = "",
    val title: String = "",
    val home: String = "",
    val away: String = "",
    val homeScore: String = "",
    val awayScore: String = "",
    val state: Int = 0, // 1 = live, 2 = finished, 0 = upcoming
    val detail: String = "",
    val startSec: Long = 0L,
    val watchable: Boolean = false,
    val fav: Boolean = false,
    val pinned: Boolean = false
)

data class SportLeague(
    val path: String,
    val name: String
)

data class SportTeam(
    val id: String,
    val name: String,
    val fav: Boolean = false
)

data class AdultState(
    val pinSet: Boolean = false,
    val hidden: Boolean = true
)

data class TvLangItem(
    val code: String,
    val name: String
)

data class TvLangsResponse(
    val current: String = "",
    val available: List<TvLangItem> = emptyList()
)
