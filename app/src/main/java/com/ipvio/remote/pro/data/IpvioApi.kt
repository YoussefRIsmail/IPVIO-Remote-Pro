package com.ipvio.remote.pro.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import javax.net.SocketFactory

class IpvioApi(private val appContext: Context? = null) {

    @Volatile
    var host: String = ""
        private set

    @Volatile
    var port: Int = 8765
        private set

    @Volatile
    var code: String = ""
        private set

    private val connectionPool = ConnectionPool(5, 30, TimeUnit.SECONDS)

    @Volatile
    private var boundClient: OkHttpClient = buildClient(null)

    @Volatile
    private var lastNetwork: android.net.Network? = null

    private fun buildClient(sf: SocketFactory?): OkHttpClient {
        val b = OkHttpClient.Builder()
            .connectionPool(connectionPool)
            .connectTimeout(3500, TimeUnit.MILLISECONDS)
            .readTimeout(8000, TimeUnit.MILLISECONDS)
            .writeTimeout(5000, TimeUnit.MILLISECONDS)
        if (sf != null) b.socketFactory(sf)
        return b.build()
    }

    private fun activeClient(): OkHttpClient {
        val net = WifiNetworkMonitor.currentOrFallback(appContext)
        if (net !== lastNetwork) {
            lastNetwork = net
            boundClient = buildClient(net?.socketFactory)
        }
        return boundClient
    }

    fun configure(newHost: String, newPort: Int, newCode: String) {
        host = LanScanner.normalizeDigits(newHost).trim()
        port = if (newPort in 1..65535) newPort else 8765
        code = LanScanner.normalizeDigits(newCode).trim()
    }

    private fun enc(v: String): String = URLEncoder.encode(v, "UTF-8")

    private suspend fun getRaw(
        path: String,
        params: Map<String, String> = emptyMap()
    ): ApiResult<String> = withContext(Dispatchers.IO) {
        val h = host
        if (h.isBlank()) return@withContext ApiResult.Error("Not connected")
        val query = buildString {
            append("code=").append(enc(code))
            for ((k, v) in params) {
                append("&").append(enc(k)).append("=").append(enc(v))
            }
        }
        val url = "http://$h:$port/api/$path?$query"
        val start = System.currentTimeMillis()
        runCatching {
            val req = Request.Builder().url(url).get().build()
            activeClient().newCall(req).execute().use { resp ->
                val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                val body = resp.body?.string().orEmpty()
                when (resp.code) {
                    403 -> ApiResult.WrongCode
                    429 -> ApiResult.Locked
                    in 200..299 -> ApiResult.Success(body, elapsed)
                    else -> ApiResult.Error("HTTP ${resp.code}", resp.code)
                }
            }
        }.getOrElse { e ->
            ApiResult.Error(e.message ?: "Network error")
        }
    }

    private inline fun <T> ApiResult<String>.mapJson(block: (String) -> T): ApiResult<T> = when (this) {
        is ApiResult.Success -> runCatching { ApiResult.Success(block(data), latencyMs) }
            .getOrElse { ApiResult.Error("Parse error: ${it.message}") }
        is ApiResult.WrongCode -> this
        is ApiResult.Locked -> this
        is ApiResult.Error -> this
    }

    suspend fun getState(): ApiResult<PlaybackState> = getRaw("state").mapJson { raw ->
        val o = JSONObject(raw)
        PlaybackState(
            active = o.optBoolean("a", o.optBoolean("active", false)),
            title = o.optString("t", o.optString("title", "")),
            playing = o.optBoolean("pl", o.optBoolean("p", o.optBoolean("playing", false))),
            posSec = o.optLong("pos", 0L),
            durSec = o.optLong("dur", 0L),
            live = o.optBoolean("l", o.optBoolean("live", false))
        )
    }

    suspend fun sendKey(key: RemoteKey, hold: Boolean = false, repeat: Int = 0): ApiResult<Unit> {
        val params = LinkedHashMap<String, String>()
        params["k"] = key.wire
        if (hold) params["hold"] = "1"
        if (repeat > 0) params["r"] = repeat.toString()
        return getRaw("key", params).mapJson { }
    }

    suspend fun control(cmd: String, value: String = ""): ApiResult<Unit> {
        val params = LinkedHashMap<String, String>()
        params["c"] = cmd
        if (value.isNotEmpty()) params["v"] = value
        return getRaw("ctl", params).mapJson { }
    }

    suspend fun play(id: String, season: Int = 0, episode: Int = 0): ApiResult<Unit> {
        val params = LinkedHashMap<String, String>()
        params["id"] = id
        if (season > 0) params["s"] = season.toString()
        if (episode > 0) params["e"] = episode.toString()
        return getRaw("play", params).mapJson { }
    }

    // Colour keys (/api/ckeys & /api/ckset)
    suspend fun getColourKeys(): ApiResult<ColourKeysConfig> = getRaw("ckeys").mapJson { parseColourKeys(it) }

    suspend fun setColourKey(slot: Int, wireValue: String): ApiResult<ColourKeysConfig> =
        getRaw("ckset", mapOf("s" to slot.toString(), "v" to wireValue)).mapJson { raw ->
            if (raw.trim().startsWith("{") && raw.contains("\"red\"")) parseColourKeys(raw)
            else ColourKeysConfig()
        }

    private fun parseColourKeys(raw: String): ColourKeysConfig {
        val o = JSONObject(raw)
        fun pairOf(key: String): Pair<ColourKeySlot, ColourKeySlot> {
            val arr = o.optJSONArray(key) ?: return (ColourKeySlot() to ColourKeySlot())
            val tap = arr.optJSONObject(0)
            val hold = arr.optJSONObject(1)
            val tapSlot = ColourKeySlot(
                value = tap?.optString("v", "none").orEmpty().ifBlank { "none" },
                label = tap?.optString("n", "").orEmpty()
            )
            val holdSlot = ColourKeySlot(
                value = hold?.optString("v", "none").orEmpty().ifBlank { "none" },
                label = hold?.optString("n", "").orEmpty()
            )
            return tapSlot to holdSlot
        }
        return ColourKeysConfig(
            red = pairOf("red"),
            green = pairOf("green"),
            yellow = pairOf("yellow"),
            blue = pairOf("blue")
        )
    }

    // Playlists (/api/pls, /api/plmain, /api/plren, /api/plcred, /api/pldel, POST /send)
    suspend fun getPlaylists(): ApiResult<List<PlaylistItem>> = getRaw("pls").mapJson { raw ->
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            PlaylistItem(
                index = o.optInt("i", i),
                name = o.optString("n", "Playlist ${i + 1}"),
                host = o.optString("h", ""),
                active = o.optBoolean("a", false),
                isXtream = o.optBoolean("x", false),
                server = o.optString("s", ""),
                user = o.optString("u", "")
            )
        }
    }

    suspend fun setMainPlaylist(index: Int): ApiResult<Unit> =
        getRaw("plmain", mapOf("i" to index.toString())).mapJson { }

    suspend fun renamePlaylist(index: Int, newName: String): ApiResult<Unit> =
        getRaw("plren", mapOf("i" to index.toString(), "n" to newName.trim())).mapJson { }

    suspend fun updateXtreamCreds(index: Int, server: String, user: String, pass: String): ApiResult<Unit> =
        getRaw(
            "plcred",
            mapOf("i" to index.toString(), "s" to server.trim(), "u" to user.trim(), "p" to pass.trim())
        ).mapJson { }

    suspend fun deletePlaylist(index: Int): ApiResult<Unit> =
        getRaw("pldel", mapOf("i" to index.toString())).mapJson { }

    suspend fun sendM3uPlaylist(url: String, name: String = ""): ApiResult<Unit> {
        val fields = LinkedHashMap<String, String>()
        fields["url"] = url.trim()
        if (name.isNotBlank()) fields["name"] = name.trim()
        return postSend(fields)
    }

    suspend fun sendXtreamPlaylist(serverHost: String, username: String, password: String, name: String = ""): ApiResult<Unit> {
        val fields = LinkedHashMap<String, String>()
        fields["host"] = serverHost.trim()
        fields["user"] = username.trim()
        fields["pass"] = password.trim()
        if (name.isNotBlank()) fields["name"] = name.trim()
        return postSend(fields)
    }

    suspend fun sendStalkerPlaylist(portalUrl: String, macAddress: String, name: String = ""): ApiResult<Unit> {
        val fields = LinkedHashMap<String, String>()
        fields["portal"] = portalUrl.trim()
        fields["mac"] = macAddress.trim()
        if (name.isNotBlank()) fields["name"] = name.trim()
        return postSend(fields)
    }

    private suspend fun postSend(fields: Map<String, String>): ApiResult<Unit> = withContext(Dispatchers.IO) {
        val h = host
        if (h.isBlank()) return@withContext ApiResult.Error("Not connected")
        val form = FormBody.Builder().add("code", code)
        for ((k, v) in fields) form.add(k, v)
        val start = System.currentTimeMillis()
        runCatching {
            val req = Request.Builder()
                .url("http://$h:$port/send")
                .post(form.build())
                .build()
            activeClient().newCall(req).execute().use { resp ->
                val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                when (resp.code) {
                    403 -> ApiResult.WrongCode
                    429 -> ApiResult.Locked
                    in 200..299 -> ApiResult.Success(Unit, elapsed)
                    else -> ApiResult.Error("HTTP ${resp.code}", resp.code)
                }
            }
        }.getOrElse { ApiResult.Error(it.message ?: "Network error") }
    }

    // Search, EPG, Browse, VOD & Series details
    suspend fun search(query: String): ApiResult<SearchResponse> =
        getRaw("search", mapOf("q" to query.take(80))).mapJson { raw ->
            val o = JSONObject(raw)
            if (o.optBoolean("loading", false)) {
                SearchResponse(loading = true)
            } else {
                SearchResponse(
                    movies = parseItems(o.optJSONArray("m"), "m"),
                    series = parseItems(o.optJSONArray("s"), "s"),
                    live = parseItems(o.optJSONArray("l"), "l")
                )
            }
        }

    suspend fun searchPrograms(query: String, upcoming: Boolean = false): ApiResult<List<ProgHit>> =
        getRaw("prog", mapOf("q" to query.take(80), "t" to if (upcoming) "up" else "live")).mapJson { raw ->
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ProgHit(
                    id = o.optString("id"),
                    channel = o.optString("ch"),
                    title = o.optString("t"),
                    startSec = o.optLong("s", 0L),
                    endSec = o.optLong("e", 0L)
                )
            }
        }

    suspend fun getResume(): ApiResult<List<ResumeItem>> = getRaw("resume").mapJson { raw ->
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            ResumeItem(
                id = o.optString("id"),
                title = o.optString("t"),
                kind = o.optString("k", "m"),
                season = o.optInt("s", 0),
                episode = o.optInt("e", 0),
                pct = o.optInt("p", 0),
                poster = o.optString("img", "")
            )
        }
    }

    suspend fun getFavorites(): ApiResult<List<MediaItem>> =
        getRaw("favs").mapJson { parseItems(JSONArray(it), "l") }

    suspend fun toggleFavorite(id: String): ApiResult<Boolean> =
        getRaw("fav", mapOf("id" to id)).mapJson { JSONObject(it).optBoolean("f", false) }

    suspend fun getLiveCategories(): ApiResult<List<CategoryItem>> = getRaw("cats").mapJson { raw ->
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            CategoryItem(group = o.optString("g"), count = o.optInt("n", 0))
        }
    }

    suspend fun getChannels(group: String): ApiResult<List<MediaItem>> =
        getRaw("channels", mapOf("g" to group)).mapJson { parseItems(JSONArray(it), "l") }

    suspend fun browseCategories(kind: String): ApiResult<List<CategoryItem>> =
        getRaw("browse", mapOf("k" to kind)).mapJson { raw ->
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                CategoryItem(group = o.optString("g"), count = o.optInt("n", 0))
            }
        }

    suspend fun browsePage(kind: String, group: String, cursor: String = ""): ApiResult<Pair<List<MediaItem>, String?>> {
        val params = LinkedHashMap<String, String>()
        params["k"] = kind
        params["g"] = group
        if (cursor.isNotEmpty()) params["o"] = cursor
        return getRaw("browse", params).mapJson { raw ->
            val o = JSONObject(raw)
            val items = parseItems(o.optJSONArray("i"), kind)
            val next = o.optString("n").takeIf { it.isNotBlank() && it != "null" }
            items to next
        }
    }

    suspend fun getInfo(id: String): ApiResult<MediaInfo> =
        getRaw("info", mapOf("id" to id)).mapJson { raw ->
            val o = JSONObject(raw)
            val gnArr = o.optJSONArray("gn")
            val genres = if (gnArr != null) {
                (0 until gnArr.length()).mapNotNull { idx -> gnArr.optString(idx).takeIf { it.isNotBlank() } }
            } else emptyList()
            MediaInfo(
                id = o.optString("id", id),
                title = o.optString("t"),
                kind = o.optString("k", "m"),
                year = o.optInt("y", 0),
                poster = o.optString("p"),
                backdrop = o.optString("b"),
                overview = o.optString("o"),
                rating = o.optDouble("r", 0.0),
                genres = genres,
                runtime = o.optInt("rt", 0),
                pct = o.optInt("pc", 0),
                season = o.optInt("s", 0),
                episode = o.optInt("e", 0)
            )
        }

    suspend fun getEpisodes(id: String): ApiResult<List<EpisodeItem>> =
        getRaw("eps", mapOf("id" to id)).mapJson { raw ->
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val epNum = o.optInt("e", o.optInt("n", i + 1))
                EpisodeItem(
                    season = o.optInt("s", 1),
                    episode = epNum,
                    title = o.optString("t").ifBlank { "Episode $epNum" }
                )
            }
        }

    // Sports Hub & Favorite Leagues/Teams
    suspend fun getSports(filter: String = "today"): ApiResult<Pair<Boolean, List<SportGame>>> =
        getRaw("sport", mapOf("v" to filter)).mapJson { raw ->
            val trimmed = raw.trim()
            if (trimmed.startsWith("{") && JSONObject(trimmed).optBoolean("off", false)) {
                true to emptyList()
            } else {
                val arr = JSONArray(trimmed)
                false to (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    SportGame(
                        key = o.optString("k"),
                        league = o.optString("lg"),
                        title = o.optString("ti"),
                        home = o.optString("h"),
                        away = o.optString("a"),
                        homeScore = o.optString("hs"),
                        awayScore = o.optString("as"),
                        state = o.optInt("st", 0),
                        detail = o.optString("d"),
                        startSec = o.optLong("t", 0L),
                        watchable = o.optBoolean("w", false),
                        fav = o.optBoolean("f", false),
                        pinned = o.optBoolean("p", false)
                    )
                }
            }
        }

    suspend fun togglePinSport(key: String): ApiResult<Boolean> =
        getRaw("spin", mapOf("k" to key)).mapJson {
            runCatching { JSONObject(it).optBoolean("p", false) }.getOrDefault(false)
        }

    suspend fun watchSport(key: String): ApiResult<String?> =
        getRaw("swatch", mapOf("k" to key)).mapJson { raw ->
            val o = JSONObject(raw)
            if (o.optBoolean("ok", true)) o.optString("ch").takeIf { it.isNotBlank() } else null
        }

    suspend fun getSportLeagues(): ApiResult<List<SportLeague>> = getRaw("sleagues").mapJson { raw ->
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            SportLeague(path = o.optString("p"), name = o.optString("n"))
        }
    }

    suspend fun getSportTeams(leaguePath: String): ApiResult<List<SportTeam>> =
        getRaw("steams", mapOf("p" to leaguePath)).mapJson { raw ->
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SportTeam(id = o.optString("id"), name = o.optString("n"), fav = o.optBoolean("f", false))
            }
        }

    suspend fun toggleSportTeamFav(leaguePath: String, teamId: String): ApiResult<Boolean> =
        getRaw("stfav", mapOf("p" to leaguePath, "id" to teamId)).mapJson {
            JSONObject(it).optBoolean("f", false)
        }

    // Managed Categories, Adult Parental Filter, and TV Language
    suspend fun getManagedCategories(area: String): ApiResult<List<ManagedCategory>> =
        getRaw("vcats", mapOf("a" to area)).mapJson { raw ->
            val arr = if (raw.trim().startsWith("[")) JSONArray(raw)
            else JSONObject(raw).optJSONArray("c") ?: JSONArray()
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ManagedCategory(
                    group = o.optString("g"),
                    count = o.optInt("n", 0),
                    label = o.optString("l"),
                    hidden = o.optBoolean("h", false),
                    fav = o.optBoolean("f", false),
                    isGenre = o.optBoolean("gen", false)
                )
            }
        }

    suspend fun setCategoryHidden(area: String, group: String, hidden: Boolean): ApiResult<Unit> =
        getRaw("vhide", mapOf("a" to area, "g" to group, "h" to if (hidden) "1" else "0")).mapJson { }

    suspend fun toggleCategoryFav(group: String): ApiResult<Unit> =
        getRaw("vfav", mapOf("g" to group)).mapJson { }

    suspend fun moveCategory(area: String, group: String, dir: String): ApiResult<Unit> =
        getRaw("vmove", mapOf("a" to area, "g" to group, "d" to dir)).mapJson { }

    suspend fun getAdultState(): ApiResult<AdultState> = getRaw("adult").mapJson { raw ->
        val o = JSONObject(raw)
        AdultState(pinSet = o.optBoolean("pin", false), hidden = o.optBoolean("hide", true))
    }

    suspend fun setAdultHidden(hide: Boolean, pin: String = ""): ApiResult<Boolean> {
        val params = LinkedHashMap<String, String>()
        params["v"] = if (hide) "1" else "0"
        if (pin.isNotEmpty()) params["pin"] = LanScanner.normalizeDigits(pin)
        return getRaw("adultset", params).mapJson { raw ->
            runCatching { JSONObject(raw).optBoolean("ok", true) }.getOrDefault(true)
        }
    }

    suspend fun getTvLanguages(): ApiResult<TvLangsResponse> = getRaw("langs").mapJson { raw ->
        val o = JSONObject(raw)
        val arr = o.optJSONArray("l") ?: JSONArray()
        val list = (0 until arr.length()).map { i ->
            val item = arr.getJSONObject(i)
            TvLangItem(code = item.optString("c"), name = item.optString("n"))
        }
        TvLangsResponse(current = o.optString("c", ""), available = list)
    }

    suspend fun setTvLanguage(langCode: String): ApiResult<Unit> =
        getRaw("setlang", mapOf("c" to langCode)).mapJson { }

    private fun parseItems(arr: JSONArray?, defaultKind: String): List<MediaItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            MediaItem(
                id = o.optString("id"),
                title = o.optString("t"),
                year = o.optInt("y", 0),
                quality = o.optString("q"),
                group = o.optString("g"),
                poster = o.optString("p"),
                rating = o.optDouble("r", 0.0),
                fav = o.optBoolean("f", false),
                nowPlaying = o.optString("np"),
                kind = o.optString("k", defaultKind).ifBlank { defaultKind }
            )
        }
    }
}
