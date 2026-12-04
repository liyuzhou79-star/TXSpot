package com.txspot.android

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Check for updates against GitHub Releases (v1.0.4).
 * The version compare and the JSON parse are pure and
 * unit-tested; only [fetchLatestRelease] touches the
 * network, with a 10 second connect and read timeout, and
 * it never fails silently — every failure comes back as a
 * Result.failure the caller must show.
 */
data class LatestRelease(
    val tag: String,
    val name: String,
    val body: String,
    val htmlUrl: String
)

/**
 * Is [latestTag] newer than [currentVersion]? Tags carry
 * a leading "v" ("v1.0.4"); versions do not. Compared
 * segment by segment as numbers, so 1.0.10 beats 1.0.9.
 * A tag that does not parse is never newer.
 */
fun isNewerVersion(latestTag: String, currentVersion: String): Boolean {
    val latest = parseVersionSegments(latestTag.trim().removePrefix("v").removePrefix("V"))
        ?: return false
    val current = parseVersionSegments(currentVersion.trim().removePrefix("v").removePrefix("V"))
        ?: return false
    val length = maxOf(latest.size, current.size)
    for (i in 0 until length) {
        val a = latest.getOrElse(i) { 0 }
        val b = current.getOrElse(i) { 0 }
        if (a != b) return a > b
    }
    return false
}

private fun parseVersionSegments(version: String): List<Int>? {
    if (version.isEmpty()) return null
    val segments = ArrayList<Int>()
    for (part in version.split(".")) {
        // "1.0.4-beta" counts as 1.0.4; anything else
        // unparsable is not a version at all.
        val digits = part.takeWhile { it.isDigit() }
        if (digits.isEmpty()) return null
        segments.add(digits.toIntOrNull() ?: return null)
    }
    return segments
}

/** Parse a /releases/latest response body. Null when it is not one. */
fun parseLatestRelease(json: String): LatestRelease? {
    return try {
        val obj = JSONObject(json)
        val tag = obj.optString("tag_name")
        if (tag.isEmpty()) return null
        LatestRelease(
            tag = tag,
            name = obj.optString("name", tag),
            body = obj.optString("body", ""),
            htmlUrl = obj.optString("html_url", "")
        )
    } catch (_: Exception) {
        null
    }
}

/** GET the latest TXSpot release from GitHub. Runs on the caller's thread. */
fun fetchLatestRelease(): Result<LatestRelease> {
    return try {
        val url = URL("https://api.github.com/repos/liyuzhou79-star/TXSpot/releases/latest")
        val connection = url.openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "TXSpot")
        try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                return Result.failure(IllegalStateException("GitHub returned $code"))
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val release = parseLatestRelease(body)
            if (release == null) {
                Result.failure(IllegalStateException("Bad release JSON"))
            } else {
                Result.success(release)
            }
        } finally {
            connection.disconnect()
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}
