package com.txspot.android

import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/**
 * Check for updates against GitHub Releases (v1.0.4).
 * The version compare and the JSON parse are pure and
 * unit-tested; only [fetchLatestRelease] and
 * [fetchReleaseNotes] touch the network, with a 10 second
 * connect and read timeout, and they never fail silently —
 * every failure comes back as a Result.failure the caller
 * must show.
 */
data class LatestRelease(
    val tag: String,
    val name: String,
    val body: String,
    val htmlUrl: String,
    /**
     * Why the changelog is missing (v1.0.7.1): the tag came
     * from the redirect, the notes fetch failed. Null when
     * the notes loaded, or when there are none to show.
     */
    val notesFailure: UpdateCheckFailure? = null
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

/**
 * Value-form save for the update dialog (v1.0.37 F1):
 * the dialog only renders two things from the failure —
 * rate-limited or not — so the code keeps just that
 * distinction, not the whole failure object.
 */
fun encodeLatestRelease(release: LatestRelease): String =
    JSONObject().apply {
        put("tag", release.tag)
        put("name", release.name)
        put("body", release.body)
        put("htmlUrl", release.htmlUrl)
        when (release.notesFailure) {
            is UpdateCheckFailure.RateLimited -> put("failure", "rate_limited")
            null -> {}
            else -> put("failure", "other")
        }
    }.toString()

/** Null when the record is not a release at all. */
fun decodeLatestRelease(json: String): LatestRelease? =
    runCatching {
        val obj = JSONObject(json)
        val tag = obj.optString("tag")
        if (tag.isEmpty()) return null
        LatestRelease(
            tag = tag,
            name = obj.optString("name", tag),
            body = obj.optString("body", ""),
            htmlUrl = obj.optString("htmlUrl", ""),
            notesFailure = when (obj.optString("failure")) {
                "rate_limited" -> UpdateCheckFailure.RateLimited()
                "other" -> UpdateCheckFailure.BadResponse()
                else -> null
            }
        )
    }.getOrNull()

/**
 * Pure: pull the release tag out of a /releases/latest
 * redirect Location
 * ("https://github.com/<owner>/<repo>/releases/tag/v1.0.8").
 * Null when the Location is not a release tag at all.
 */
fun parseLatestTagFromLocation(location: String?): String? {
    if (location.isNullOrBlank()) return null
    val marker = "/releases/tag/"
    val index = location.indexOf(marker)
    if (index < 0) return null
    val tag = location.substring(index + marker.length)
        .substringBefore("?").substringBefore("#").trim()
    return tag.takeIf { it.isNotEmpty() }
}

/** Why an update check failed, so the UI can say the real reason instead of one blanket line. */
sealed class UpdateCheckFailure(message: String) : Exception(message) {
    /** Nothing reachable: no network, DNS dead, or the connection refused. */
    class NoNetwork : UpdateCheckFailure("no network")

    /** GitHub did not answer within the timeout. */
    class Timeout : UpdateCheckFailure("timed out")

    /** GitHub answered, but with an error status; [githubMessage] is its own wording, if any. */
    class HttpStatus(val code: Int, val githubMessage: String?) :
        UpdateCheckFailure("GitHub returned $code")

    /** GitHub answered 200, but the body is not a release. */
    class BadResponse : UpdateCheckFailure("bad release JSON")

    /**
     * GitHub is rate-limiting the check. The app's own taps
     * are rare — one tap, one request, no background
     * re-checks — so when this fires on a shared outgoing
     * IP, the quota was eaten by other people, not by
     * tapping too often.
     */
    class RateLimited : UpdateCheckFailure("GitHub rate limit")
}

/**
 * Pure: sort an exception into one of the failures. A
 * timeout is a timeout, not "no network"; anything else
 * from the socket layer means the phone could not reach
 * GitHub at all.
 */
fun classifyUpdateError(e: Exception): UpdateCheckFailure = when (e) {
    is UpdateCheckFailure -> e
    is SocketTimeoutException -> UpdateCheckFailure.Timeout()
    is UnknownHostException, is ConnectException -> UpdateCheckFailure.NoNetwork()
    is IOException -> UpdateCheckFailure.NoNetwork()
    else -> UpdateCheckFailure.BadResponse()
}

/** Pure: pull GitHub's own "message" out of an error body, or null when there is none. */
fun githubErrorMessage(json: String): String? {
    return try {
        JSONObject(json).optString("message").takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }
}

/** Pure: is this GitHub's "you asked too often" message? Unauthenticated API calls are capped at 60/hour per IP. */
fun isRateLimitMessage(message: String?): Boolean =
    message != null && message.contains("rate limit", ignoreCase = true)

/**
 * GET the latest TXSpot release tag from GitHub. Runs on
 * the caller's thread.
 *
 * v1.0.7.1: the tag comes from the github.com
 * /releases/latest redirect, not the api.github.com
 * endpoint — the web redirect costs no API quota, so a
 * shared outgoing IP's 60/hour API budget can no longer
 * block the check. The redirect only carries the tag
 * (name = tag, body empty): the changelog still comes
 * from the API, but only when an update really exists
 * (see fetchReleaseNotes).
 */
fun fetchLatestRelease(): Result<LatestRelease> {
    return try {
        val url = URL("https://github.com/liyuzhou79-star/TXSpot/releases/latest")
        val connection = url.openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        // Follow the redirect by hand: the Location header
        // is the answer. Letting the client follow it would
        // fetch the whole release page for nothing.
        connection.instanceFollowRedirects = false
        // Every tap re-checks online: never serve a cached
        // answer, from this device or from a carrier proxy
        // in the middle.
        connection.useCaches = false
        connection.setRequestProperty("User-Agent", "TXSpot")
        connection.setRequestProperty("Cache-Control", "no-cache")
        connection.setRequestProperty("Pragma", "no-cache")
        try {
            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_FORBIDDEN || code == 429) {
                return Result.failure(UpdateCheckFailure.RateLimited())
            }
            if (code != HttpURLConnection.HTTP_MOVED_PERM &&
                code != HttpURLConnection.HTTP_MOVED_TEMP &&
                code != HttpURLConnection.HTTP_SEE_OTHER &&
                code != 307 && code != 308
            ) {
                return Result.failure(
                    if (code == HttpURLConnection.HTTP_OK) {
                        UpdateCheckFailure.BadResponse()
                    } else {
                        UpdateCheckFailure.HttpStatus(code, null)
                    }
                )
            }
            val tag = parseLatestTagFromLocation(
                connection.getHeaderField("Location")
            )
            if (tag == null) {
                return Result.failure(UpdateCheckFailure.BadResponse())
            }
            Result.success(
                LatestRelease(
                    tag = tag,
                    name = tag,
                    body = "",
                    htmlUrl = "https://github.com/liyuzhou79-star/TXSpot/releases/tag/$tag"
                )
            )
        } finally {
            connection.disconnect()
        }
    } catch (e: Exception) {
        // Never swallow coroutine cancellation as a
        // "failure": the caller must see the cancel.
        if (e is CancellationException) throw e
        Result.failure(classifyUpdateError(e))
    }
}

/**
 * One API call for the changelog of [tag], only when an
 * update really exists. The tag check above costs no API
 * quota; this is the single API request per update found.
 * A rate limit here does not hide the update — the caller
 * still shows the new version, just without its notes.
 */
fun fetchReleaseNotes(tag: String): Result<LatestRelease> {
    return try {
        val url = URL("https://api.github.com/repos/liyuzhou79-star/TXSpot/releases/tags/$tag")
        val connection = url.openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.useCaches = false
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "TXSpot")
        connection.setRequestProperty("Cache-Control", "no-cache")
        connection.setRequestProperty("Pragma", "no-cache")
        try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                // Keep GitHub's own wording (rate limit, abuse
                // block, server error): the UI tells the user
                // which one it was instead of one blanket line.
                val errorBody = try {
                    connection.errorStream?.bufferedReader()?.use { it.readText() }
                } catch (_: Exception) {
                    null
                }
                val message = errorBody?.let { githubErrorMessage(it) }
                if ((code == HttpURLConnection.HTTP_FORBIDDEN || code == 429) &&
                    isRateLimitMessage(message)
                ) {
                    return Result.failure(UpdateCheckFailure.RateLimited())
                }
                return Result.failure(
                    UpdateCheckFailure.HttpStatus(code, message)
                )
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val release = parseLatestRelease(body)
            if (release == null) {
                Result.failure(UpdateCheckFailure.BadResponse())
            } else {
                Result.success(release)
            }
        } finally {
            connection.disconnect()
        }
    } catch (e: Exception) {
        // Never swallow coroutine cancellation as a
        // "failure": the caller must see the cancel.
        if (e is CancellationException) throw e
        Result.failure(classifyUpdateError(e))
    }
}
