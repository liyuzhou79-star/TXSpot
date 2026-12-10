package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatBallTest {

    @Test
    fun line_routeStation() {
        assertEquals(
            FloatBallLine.RouteStation(3, 5),
            floatBallLine(false, 0, 0, true, 3, 5)
        )
    }

    @Test
    fun line_marksIndex() {
        assertEquals(
            FloatBallLine.MarksIndex(2, 4),
            floatBallLine(true, 1, 4, false, 0, 0)
        )
    }

    @Test
    fun line_marksWinsOverRoute() {
        assertEquals(
            FloatBallLine.MarksIndex(1, 3),
            floatBallLine(true, 0, 3, true, 2, 5)
        )
    }

    @Test
    fun line_singlePoint() {
        assertEquals(
            FloatBallLine.Mocking,
            floatBallLine(false, 0, 0, false, 0, 0)
        )
    }

    @Test
    fun duration_zero() {
        assertEquals("00:00", formatBallDuration(0))
    }

    @Test
    fun duration_seconds() {
        assertEquals("00:59", formatBallDuration(59))
    }

    @Test
    fun duration_minutes() {
        assertEquals("01:01", formatBallDuration(61))
    }

    @Test
    fun duration_hours() {
        assertEquals("1:01:01", formatBallDuration(3661))
    }

    @Test
    fun elapsed_running() {
        // Started at 1000, now 65_000: 64 seconds connected.
        assertEquals(64L, ballElapsedSeconds(65_000L, 1_000L))
    }

    @Test
    fun elapsed_pausedStillWallClock() {
        // Started at 1000, 10 s of earlier pauses, paused
        // again at 21_000, now 61_000: the ball keeps
        // wall-clock like the notification and the home
        // status line (v1.0.59) — 60 s, not 10 s
        // (v1.0.96 F1).
        assertEquals(60L, ballElapsedSeconds(61_000L, 1_000L))
    }

    @Test
    fun clamp_insideUnchanged() {
        assertEquals(100 to 200, clampFloatBallPosition(100, 200, 1080, 2400, 200, 200))
    }

    @Test
    fun clamp_outsideClamped() {
        assertEquals(0 to 0, clampFloatBallPosition(-50, -10, 1080, 2400, 200, 200))
        assertEquals(
            880 to 2200,
            clampFloatBallPosition(2000, 3000, 1080, 2400, 200, 200)
        )
    }

    @Test
    fun vendorHint_meizuAnyFailure_shows() {
        assertTrue(shouldShowBallVendorHint("BadTokenException: x", "Meizu", "Flyme 10"))
        assertTrue(shouldShowBallVendorHint("WindowNotShown: x", "Meizu", "Flyme 10"))
        assertTrue(shouldShowBallVendorHint("IllegalStateException: x", "MEIZU", ""))
    }

    @Test
    fun vendorHint_otherPhones_onlyBlockedWindowKinds() {
        assertTrue(shouldShowBallVendorHint("SecurityException: x", "Xiaomi", ""))
        assertTrue(shouldShowBallVendorHint("WindowNotShown: x", "samsung", ""))
        assertFalse(shouldShowBallVendorHint("IllegalStateException: x", "Xiaomi", ""))
        assertFalse(shouldShowBallVendorHint("", "Meizu", "Flyme 10"))
    }

    @Test
    fun vendorHint_localizedNotShown_keepsWindowNotShownPrefix() {
        // The not-shown reason is a localized string now
        // (v1.0.42 F1), but it must still start with the
        // "WindowNotShown" tag: the vendor-hint check keys
        // off that prefix, and the English text has to
        // trigger it too.
        assertTrue(
            shouldShowBallVendorHint(
                "WindowNotShown: The overlay was added but never showed up — the system may have blocked it",
                "samsung", ""
            )
        )
    }

    @Test
    fun notShown_screenOff_neverFails() {
        assertFalse(shouldFailBallNotShown(100_000L, 90_000L, false, 0, 0))
    }

    @Test
    fun notShown_withinGrace_neverFails() {
        assertFalse(shouldFailBallNotShown(101_999L, 100_000L, true, 0, 0))
    }

    @Test
    fun notShown_afterGrace_zeroSize_fails() {
        assertTrue(shouldFailBallNotShown(102_000L, 100_000L, true, 0, 0))
        assertTrue(shouldFailBallNotShown(105_000L, 100_000L, true, 200, 0))
    }

    @Test
    fun notShown_afterGrace_hasSize_ok() {
        assertFalse(shouldFailBallNotShown(105_000L, 100_000L, true, 200, 200))
        assertFalse(shouldFailBallNotShown(105_000L, 0L, true, 0, 0))
    }

    // Map ball-failure banner (v1.0.13 F5).

    @Test
    fun banner_notMocking_hidden() {
        assertFalse(shouldShowBallBanner(false, true, "WindowNotShown", 1000L, ""))
    }

    @Test
    fun banner_ballOff_hidden() {
        assertFalse(shouldShowBallBanner(true, false, "WindowNotShown", 1000L, ""))
    }

    @Test
    fun banner_blankError_hidden() {
        assertFalse(shouldShowBallBanner(true, true, "   ", 1000L, ""))
    }

    @Test
    fun banner_dismissedSameFailure_hidden() {
        val key = ballBannerKey("WindowNotShown", 1000L)
        assertFalse(shouldShowBallBanner(true, true, "WindowNotShown", 1000L, key))
    }

    @Test
    fun banner_freshFailure_shown() {
        assertTrue(shouldShowBallBanner(true, true, "WindowNotShown", 1000L, ""))
        assertTrue(
            shouldShowBallBanner(
                true, true, "WindowNotShown", 1000L,
                ballBannerKey("Other error", 900L)
            )
        )
    }

    @Test
    fun banner_sameWordsNewTime_shown() {
        // Same text recorded again is a new failure:
        // dismissing the old one must not swallow it.
        val oldKey = ballBannerKey("WindowNotShown", 1000L)
        assertTrue(shouldShowBallBanner(true, true, "WindowNotShown", 2000L, oldKey))
    }

    // Expanded card window (v1.0.23 F1): the card is
    // wider and taller than the ball, so the folded
    // anchor clamp is not enough. Screen 1080x2400,
    // ball window 263 px, card 788x473 px (Meizu 20,
    // density 2.625).

    @Test
    fun expanded_leftHalf_rightEdgeInside() {
        // Ball at x=409 (left half): the card runs right
        // from the anchor — 409 + 788 = 1197 would run
        // off a 1080 screen, so it pins to 1080 - 788.
        assertEquals(
            292 to 500,
            expandedBallWindowPosition(409, 500, 1080, 2400, 263, 788, 473, true)
        )
    }

    @Test
    fun expanded_rightHalf_leftEdgeInside() {
        // Ball at x=700 (right half): the card grows left
        // from the ball's right edge — 700 + 263 - 788.
        assertEquals(
            175 to 500,
            expandedBallWindowPosition(700, 500, 1080, 2400, 263, 788, 473, false)
        )
    }

    @Test
    fun expanded_rightHalf_cardWiderThanRoom_pinsLeft() {
        // Ball just right of centre (x=450, tab on the
        // right): the card growing left from the ball's
        // right edge would start at 450 + 263 - 788 =
        // -75, so it pins to the left edge.
        assertEquals(
            0 to 500,
            expandedBallWindowPosition(450, 500, 1080, 2400, 263, 788, 473, false)
        )
    }

    @Test
    fun expanded_nearBottom_bottomEdgeInside() {
        // Ball at y=2000: the card is 473 tall, so
        // 2000 + 473 runs off a 2400 screen — pins up.
        assertEquals(
            100 to 1927,
            expandedBallWindowPosition(100, 2000, 1080, 2400, 263, 788, 473, true)
        )
    }

    @Test
    fun expanded_cardBiggerThanScreen_pinsOrigin() {
        assertEquals(
            0 to 0,
            expandedBallWindowPosition(100, 100, 500, 400, 263, 788, 473, true)
        )
    }

    // Stale expanded card (v1.0.84 F1): a timer firing
    // "开始模拟" tops a running walk, so the feed flips
    // to a single point while the manager stays alive —
    // an open walk card must fold itself.

    @Test
    fun collapse_expandedSinglePoint_folds() {
        assertTrue(shouldCollapseBallCard(true, FloatBallLine.Mocking))
    }

    @Test
    fun collapse_expandedWalk_stays() {
        assertFalse(
            shouldCollapseBallCard(true, FloatBallLine.RouteStation(2, 5))
        )
        assertFalse(
            shouldCollapseBallCard(true, FloatBallLine.MarksIndex(1, 3))
        )
    }

    @Test
    fun collapse_foldedSinglePoint_nothingToFold() {
        assertFalse(shouldCollapseBallCard(false, FloatBallLine.Mocking))
    }
}
