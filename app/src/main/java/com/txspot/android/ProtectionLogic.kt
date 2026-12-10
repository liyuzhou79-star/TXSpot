package com.txspot.android

import java.security.MessageDigest
import java.security.SecureRandom

/** App protection (v1.0.7 F9). Pure logic, no Android imports. */

const val PIN_MIN_LENGTH = 4
const val PIN_MAX_LENGTH = 6
const val LOCKOUT_AFTER_FAILURES = 5
const val LOCKOUT_MILLIS = 30_000L

/** A PIN is 4–6 digits. */
fun isValidPin(pin: String): Boolean =
    pin.length in PIN_MIN_LENGTH..PIN_MAX_LENGTH && pin.all { it.isDigit() }

/** Fresh random salt, hex-encoded (16 bytes). */
fun generatePinSalt(): String {
    val bytes = ByteArray(16)
    SecureRandom().nextBytes(bytes)
    return bytes.joinToString("") { "%02x".format(it) }
}

/** salted SHA-256 of a PIN. The PIN itself is never stored. */
fun hashPin(pin: String, salt: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val bytes = digest.digest((salt + ":" + pin).toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
}

fun verifyPin(pin: String, salt: String, hash: String): Boolean {
    if (salt.isEmpty() || hash.isEmpty()) return false
    return hashPin(pin, salt) == hash
}

/**
 * One wrong-PIN attempt against the shared failure counter.
 * The lock screen and the protection page's PIN dialog use
 * the same counter (v1.0.49 F1): the dialog used to count
 * nothing at all, so the 5-wrong lockout only guarded one
 * of the two doors into the same PIN. At the 5th failure
 * the stored count resets to 0 and the lockout runs.
 */
data class PinFailureOutcome(val failures: Int, val lockoutUntilMillis: Long)

fun pinFailureOutcome(nowMillis: Long, failuresSoFar: Int): PinFailureOutcome {
    val failures = failuresSoFar + 1
    val until = lockoutUntilForFailures(nowMillis, failures)
    return PinFailureOutcome(if (until > 0) 0 else failures, until)
}

/** True while the lockout from too many wrong PINs is still running. */
fun isLockoutActive(nowMillis: Long, lockoutUntilMillis: Long): Boolean =
    lockoutUntilMillis > nowMillis

/** When the next lockout ends, given the failure count just reached (0 = no lockout). */
fun lockoutUntilForFailures(nowMillis: Long, failures: Int): Long =
    if (failures >= LOCKOUT_AFTER_FAILURES) nowMillis + LOCKOUT_MILLIS else 0L

/**
 * Auto-lock: true when the app has been in the background longer than
 * the timeout. timeoutSeconds <= 0 means "immediately"; an unknown
 * background time locks too (fresh process start).
 */
fun shouldLock(nowMillis: Long, backgroundSinceMillis: Long, timeoutSeconds: Int): Boolean {
    if (timeoutSeconds <= 0) return true
    if (backgroundSinceMillis <= 0) return true
    return nowMillis - backgroundSinceMillis >= timeoutSeconds * 1000L
}

/**
 * Whether the lock screen shows at Activity start (v1.0.64
 * F1). A fresh process has never unlocked, so the lock
 * shows when it is on. A rebuild inside the same process
 * (rotation, language switch, dark/light switch) keeps the
 * session the user already unlocked — onCreate used to
 * treat every start as a fresh process and re-locked on
 * every rotation.
 */
fun shouldLockAtStartup(lockEnabled: Boolean, unlockedInProcess: Boolean): Boolean =
    lockEnabled && !unlockedInProcess

/** A new screenshot file? Name or path mentions screenshots. */
fun isScreenshotName(name: String, path: String): Boolean {
    val hay = "$name $path".lowercase()
    return hay.contains("screenshot") || hay.contains("截屏")
}

/**
 * A saved screen-recording file? Name or path says so. This only fires
 * AFTER the recording is saved — Android has no public API that reports
 * a recording while it is running.
 */
fun isScreenRecordingName(name: String, path: String): Boolean {
    val hay = "$name $path".lowercase()
    return hay.contains("screen_recording") ||
        hay.contains("screenrecord") ||
        hay.contains("screen record") ||
        hay.contains("录屏")
}

/**
 * Media permissions the screen watch needs, by SDK (v1.1.36
 * F1). Android 13 (API 33) split media access: images need
 * READ_MEDIA_IMAGES, videos need READ_MEDIA_VIDEO. Older
 * versions use the single READ_EXTERNAL_STORAGE. The watch
 * reads both the Images and the Video MediaStore, so on 33+
 * both grants are required — checking only the images one
 * left saved recordings silently undetected (the video query
 * just returns no rows, no error) while the protection page
 * still said "granted". Plain string literals, no android.*
 * imports, so the local JVM tests can compile this file.
 */
fun requiredMediaPermissions(sdkInt: Int): List<String> =
    if (sdkInt >= 33) {
        listOf(
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_MEDIA_VIDEO"
        )
    } else {
        listOf("android.permission.READ_EXTERNAL_STORAGE")
    }

/** One recent media row, newest first, for the screen-watch picker (v1.0.57 F2). */
data class ScreenWatchRow(
    val key: String,
    val isScreenshot: Boolean,
    val isRecording: Boolean,
    val addedMillis: Long
)

/**
 * Pick the media row to warn about. Rows come newest
 * first; only rows inside the recent window count. The
 * first screenshot or recording decides: stopping there
 * keeps one warning per event and can never warn about
 * the same file twice (the last-notified key holds a
 * single file). A burst of two screenshots in one scan
 * still warns only about the newer one, as before — what
 * this fixes is a screenshot hidden behind a newer
 * non-screenshot file, which the old "newest row only"
 * read never examined at all.
 */
fun pickScreenWatchCandidate(
    rows: List<ScreenWatchRow>,
    lastNotifiedKey: String?,
    nowMillis: Long,
    recentWindowMillis: Long = 60_000L
): ScreenWatchRow? {
    for (row in rows) {
        // Rows come newest first: once one is too old,
        // every row after it is older still.
        if (nowMillis - row.addedMillis > recentWindowMillis) break
        if (!row.isScreenshot && !row.isRecording) continue
        return if (row.key == lastNotifiedKey) null else row
    }
    return null
}
