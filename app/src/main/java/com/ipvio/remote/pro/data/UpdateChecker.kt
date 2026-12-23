// Copyright (c) 2026 En. Youssef Reda — All Rights Reserved. Unauthorized modification or redistribution prohibited.
package com.ipvio.remote.pro.data

import com.ipvio.remote.pro.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ReleaseUpdateInfo(
    val tagName: String,
    val name: String,
    val body: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?
)

/**
 * Lightweight, Play-Store-safe GitHub Release update checker.
 * Only checks the public releases/latest metadata and lets the user open the download link
 * in their browser via Intent.ACTION_VIEW. Never downloads or installs APKs in-app and never
 * requires REQUEST_INSTALL_PACKAGES.
 */
object UpdateChecker {

    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/YoussefRIsmail/IPVIO-Remote-Pro/releases/latest"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .writeTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Checks GitHub for a newer release than [BuildConfig.VERSION_NAME].
     * Returns [ReleaseUpdateInfo] only when a newer version is available, or `null` if up-to-date,
     * disabled, offline, or rate-limited (fails silently).
     */
    suspend fun checkLatestRelease(): ReleaseUpdateInfo? = withContext(Dispatchers.IO) {
        if (!BuildConfig.ENABLE_GITHUB_UPDATE_CHECK) return@withContext null
        runCatching {
            val req = Request.Builder()
                .url(LATEST_RELEASE_URL)
                .header("Accept", "application/vnd.github+json")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val raw = resp.body?.string().orEmpty()
                if (raw.isBlank()) return@withContext null

                val json = JSONObject(raw)
                val tagName = json.optString("tag_name").trim()
                val htmlUrl = json.optString("html_url").trim()
                if (tagName.isBlank() || htmlUrl.isBlank()) return@withContext null

                if (!isNewerVersion(tagName, BuildConfig.VERSION_NAME)) {
                    return@withContext null
                }

                val assets = json.optJSONArray("assets")
                var apkUrl: String? = null
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val assetName = asset.optString("name")
                        val downloadUrl = asset.optString("browser_download_url")
                        if (assetName.endsWith(".apk", ignoreCase = true) && downloadUrl.isNotBlank()) {
                            apkUrl = downloadUrl
                            break
                        }
                    }
                }

                ReleaseUpdateInfo(
                    tagName = tagName,
                    name = json.optString("name").ifBlank { tagName },
                    body = json.optString("body").trim(),
                    htmlUrl = htmlUrl,
                    apkDownloadUrl = apkUrl
                )
            }
        }.getOrNull()
    }

    /**
     * Semantic version comparison (strips any leading 'v'/'V' and optional '-suffix').
     * Returns true strictly when [remoteTag] > [currentVersion].
     */
    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val remote = parseSemver(remoteTag)
        val current = parseSemver(currentVersion)
        val maxLen = maxOf(remote.size, current.size)
        for (i in 0 until maxLen) {
            val r = remote.getOrElse(i) { 0 }
            val c = current.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun parseSemver(raw: String): List<Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        return cleaned.split('.').map { part ->
            part.filter { it.isDigit() }.toIntOrNull() ?: 0
        }
    }
}
