package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** App protection (v1.0.7 F9). */
class AppProtectionTest {

    @Test
    fun pinVerifies() {
        val salt = generatePinSalt()
        val hash = hashPin("1234", salt)
        assertTrue(verifyPin("1234", salt, hash))
    }

    @Test
    fun pinWrongFails() {
        val salt = generatePinSalt()
        val hash = hashPin("1234", salt)
        assertFalse(verifyPin("1235", salt, hash))
    }

    @Test
    fun pinSaltChangesHash() {
        assertNotEquals(hashPin("1234", "aaa"), hashPin("1234", "bbb"))
    }

    @Test
    fun pinFailureOutcomeCountsUp() {
        val now = 1_000_000L
        val first = pinFailureOutcome(now, 0)
        assertEquals(1, first.failures)
        assertEquals(0L, first.lockoutUntilMillis)
        val fourth = pinFailureOutcome(now, 3)
        assertEquals(4, fourth.failures)
        assertEquals(0L, fourth.lockoutUntilMillis)
    }

    @Test
    fun pinFailureOutcomeLocksOutAtFive() {
        val now = 1_000_000L
        val fifth = pinFailureOutcome(now, 4)
        assertEquals(0, fifth.failures)
        assertEquals(now + 30_000L, fifth.lockoutUntilMillis)
    }

    @Test
    fun lockoutAfterFiveFailures() {
        val now = 1_000_000L
        assertEquals(now + 30_000L, lockoutUntilForFailures(now, 5))
        assertEquals(0L, lockoutUntilForFailures(now, 4))
    }

    @Test
    fun lockoutActiveWhileRunning() {
        assertTrue(isLockoutActive(1_000_000L, 1_010_000L))
    }

    @Test
    fun lockoutExpired() {
        assertFalse(isLockoutActive(1_020_000L, 1_010_000L))
    }

    @Test
    fun shouldLockImmediately() {
        assertTrue(shouldLock(1_000_000L, 999_000L, 0))
    }

    @Test
    fun shouldLockByTimeout() {
        // 60 s timeout: back within 30 s → no lock; back after 90 s → lock.
        assertFalse(shouldLock(1_030_000L, 1_000_000L, 60))
        assertTrue(shouldLock(1_090_000L, 1_000_000L, 60))
    }

    @Test
    fun startupLocksFreshProcess() {
        // Lock on, this process never unlocked → lock (v1.0.64 F1).
        assertTrue(shouldLockAtStartup(true, false))
    }

    @Test
    fun startupKeepsUnlockedSession() {
        // Lock on, but this process already unlocked (a rebuild
        // inside it: rotation, language switch) → stay unlocked.
        assertFalse(shouldLockAtStartup(true, true))
    }

    @Test
    fun startupNeverLocksWhenLockOff() {
        assertFalse(shouldLockAtStartup(false, false))
        assertFalse(shouldLockAtStartup(false, true))
    }

    @Test
    fun screenshotNames() {
        assertTrue(isScreenshotName("Screenshot_20261204.png", "/DCIM/Screenshots/"))
        assertTrue(isScreenshotName("截屏_20261204.jpg", "/Pictures/"))
        assertFalse(isScreenshotName("IMG_001.jpg", "/DCIM/Camera/"))
    }

    @Test
    fun recordingNames() {
        assertTrue(isScreenRecordingName("Screen_recording_20261204.mp4", "/Movies/"))
        assertTrue(isScreenRecordingName("录屏.mp4", "/Movies/"))
        assertFalse(isScreenRecordingName("IMG_001.mp4", "/DCIM/Camera/"))
    }

    @Test
    fun screenWatchPicksScreenshotBehindPhoto() {
        val now = 1_000_000L
        val rows = listOf(
            ScreenWatchRow("photo", false, false, now - 1_000L),
            ScreenWatchRow("shot", true, false, now - 2_000L)
        )
        assertEquals("shot", pickScreenWatchCandidate(rows, "", now)?.key)
    }

    @Test
    fun screenWatchSkipsAlreadyNotified() {
        val now = 1_000_000L
        val rows = listOf(
            ScreenWatchRow("shot", true, false, now - 1_000L)
        )
        assertEquals(null, pickScreenWatchCandidate(rows, "shot", now))
    }

    @Test
    fun screenWatchIgnoresOldRows() {
        val now = 1_000_000L
        val rows = listOf(
            ScreenWatchRow("shot", true, false, now - 61_000L)
        )
        assertEquals(null, pickScreenWatchCandidate(rows, "", now))
    }

    @Test
    fun screenWatchEmptyIsNull() {
        assertEquals(null, pickScreenWatchCandidate(emptyList(), "", 1_000_000L))
    }

    @Test
    fun screenWatchPicksRecording() {
        val now = 1_000_000L
        val rows = listOf(
            ScreenWatchRow("rec", false, true, now - 1_000L)
        )
        assertEquals("rec", pickScreenWatchCandidate(rows, "", now)?.key)
    }

    @Test
    fun screenWatchPicksNewestScreenshot() {
        val now = 1_000_000L
        val rows = listOf(
            ScreenWatchRow("new", true, false, now - 1_000L),
            ScreenWatchRow("old", true, false, now - 2_000L)
        )
        assertEquals("new", pickScreenWatchCandidate(rows, "", now)?.key)
    }

    @Test
    fun mediaPermissionsOldSdkUseStorage() {
        assertEquals(
            listOf("android.permission.READ_EXTERNAL_STORAGE"),
            requiredMediaPermissions(29)
        )
        assertEquals(
            listOf("android.permission.READ_EXTERNAL_STORAGE"),
            requiredMediaPermissions(32)
        )
    }

    @Test
    fun mediaPermissionsApi33NeedImagesAndVideo() {
        assertEquals(
            listOf(
                "android.permission.READ_MEDIA_IMAGES",
                "android.permission.READ_MEDIA_VIDEO"
            ),
            requiredMediaPermissions(33)
        )
    }

    @Test
    fun mediaPermissionsNewerSdkNeedImagesAndVideo() {
        assertEquals(
            listOf(
                "android.permission.READ_MEDIA_IMAGES",
                "android.permission.READ_MEDIA_VIDEO"
            ),
            requiredMediaPermissions(36)
        )
    }
}
