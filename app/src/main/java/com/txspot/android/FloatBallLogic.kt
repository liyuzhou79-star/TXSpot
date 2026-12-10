package com.txspot.android

/**
 * Pure logic for the floating status ball (v1.0.7 F6).
 * No Android imports, so it compiles in the local
 * kotlinc check — see FloatBallTest.
 */

/** What the ball's small line shows. */
sealed interface FloatBallLine {
    /** Single-point feed: no station to count. */
    data object Mocking : FloatBallLine

    /** Route walk: which stop (1-based) of how many. */
    data class RouteStation(val number: Int, val total: Int) : FloatBallLine

    /** Multi-mark walk: which mark (1-based) of how many. */
    data class MarksIndex(val number: Int, val total: Int) : FloatBallLine
}

/**
 * Pick the ball's line from the live feed state. A marks
 * walk wins over a route walk — the same priority as
 * resumeDecision, and the two can never run together
 * anyway.
 */
fun floatBallLine(
    isMarksWalking: Boolean,
    marksIndex: Int,
    marksTotal: Int,
    isRouteWalking: Boolean,
    routeStation: Int,
    routeTotal: Int
): FloatBallLine = when {
    isMarksWalking -> FloatBallLine.MarksIndex(marksIndex + 1, marksTotal)
    isRouteWalking -> FloatBallLine.RouteStation(routeStation, routeTotal)
    else -> FloatBallLine.Mocking
}

/**
 * Should an open walk card fold itself (v1.0.84 F1)?
 * A timer firing "开始模拟" tops a running walk — the
 * feed flips to a single point while the service (and
 * the ball manager) stay alive — so an expanded card
 * would linger over a feed that has no station and no
 * direction. Only the expanded-plus-single-point
 * combination is stale: a walk switching to another
 * walk keeps a walk card, and a folded ball is already
 * the single-point ball.
 */
fun shouldCollapseBallCard(expanded: Boolean, line: FloatBallLine): Boolean =
    expanded && line is FloatBallLine.Mocking

/**
 * Connected duration for the top of the single-point
 * ball: "05:32", past an hour "1:05:32". Negative input
 * (clock skew) reads as zero.
 */
fun formatBallDuration(elapsedSeconds: Long): String {
    val total = elapsedSeconds.coerceAtLeast(0L)
    val seconds = total % 60
    val minutes = (total / 60) % 60
    val hours = total / 3600
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

/**
 * Seconds the feed has actually been connected at
 * [nowMillis]: wall-clock since [startedAtMillis] minus
 * all paused stretches. While paused, the stretch since
 * [pausedSinceMillis] (0 when not paused) is excluded
 * too, so the number freezes the moment it pauses.
 */
fun ballElapsedSeconds(
    nowMillis: Long,
    startedAtMillis: Long,
    pausedTotalMillis: Long,
    pausedSinceMillis: Long
): Long {
    val pausedPart = pausedTotalMillis +
        if (pausedSinceMillis > 0) nowMillis - pausedSinceMillis else 0L
    return ((nowMillis - startedAtMillis - pausedPart) / 1000).coerceAtLeast(0L)
}

/**
 * Keep the ball inside the screen: clamp the top-left
 * corner so the whole window stays visible. A window
 * bigger than the screen pins to (0, 0).
 */
fun clampFloatBallPosition(
    x: Int,
    y: Int,
    screenW: Int,
    screenH: Int,
    windowW: Int,
    windowH: Int
): Pair<Int, Int> =
    x.coerceIn(0, (screenW - windowW).coerceAtLeast(0)) to
        y.coerceIn(0, (screenH - windowH).coerceAtLeast(0))

/**
 * Where the expanded card's window goes (v1.0.23 F1):
 * the card is wider and taller than the ball, so the
 * folded anchor clamp is not enough — on the left half
 * the card runs right from the anchor and its right
 * edge (with the XX and the stop button) can run off
 * screen, and near the bottom the button row can be
 * cut. The anchor itself never moves: collapsing puts
 * the ball back exactly where it was. A card bigger
 * than the screen pins to (0, 0).
 */
fun expandedBallWindowPosition(
    anchorX: Int,
    anchorY: Int,
    screenW: Int,
    screenH: Int,
    containerW: Int,
    cardW: Int,
    cardH: Int,
    tabOnLeft: Boolean
): Pair<Int, Int> {
    val x = if (tabOnLeft) {
        anchorX
    } else {
        // The ball's right edge stays put: the card
        // grows left from it.
        anchorX + containerW - cardW
    }.coerceIn(0, (screenW - cardW).coerceAtLeast(0))
    val y = anchorY.coerceIn(0, (screenH - cardH).coerceAtLeast(0))
    return x to y
}

/**
 * Should settings show the "allow background pop-ups"
 * vendor hint under a ball failure (v1.0.9 ball
 * follow-up)? On a Meizu / Flyme phone, any failure is
 * most plausibly that gate — Flyme refuses the window
 * without a SecurityException, or accepts it and never
 * shows it (WindowNotShown). Elsewhere the hint only
 * applies to the two failure kinds that mean the system
 * blocked the window.
 */
fun shouldShowBallVendorHint(
    error: String,
    manufacturer: String,
    display: String
): Boolean {
    if (error.isBlank()) return false
    val meizu = manufacturer.equals("meizu", ignoreCase = true) ||
        display.contains("flyme", ignoreCase = true)
    return meizu ||
        error.startsWith("SecurityException") ||
        error.startsWith("WindowNotShown")
}

/**
 * Key for one recorded ball failure, for the map
 * banner's dismiss (v1.0.13 F5): the error text plus
 * when it was recorded, so dismissing one failure does
 * not swallow the next one — even the same words
 * recorded again count as new.
 */
fun ballBannerKey(error: String, errorAtMillis: Long): String =
    "$errorAtMillis|$error"

/**
 * Should the map show the "ball failed" banner
 * (v1.0.13 F5)? Only while a feed is running, the ball
 * switch is on, and a failure is recorded — and not
 * when the user already dismissed this exact failure.
 * A feed that stopped, a switch the user turned off,
 * or a dismissed failure all hide it; a new failure
 * (new text or new time) brings it back.
 */
fun shouldShowBallBanner(
    mocking: Boolean,
    ballEnabled: Boolean,
    error: String,
    errorAtMillis: Long,
    dismissedKey: String
): Boolean {
    if (!mocking || !ballEnabled || error.isBlank()) return false
    return dismissedKey != ballBannerKey(error, errorAtMillis)
}

/**
 * Backstop for the 1.5 s show check (v1.0.10 F3): the
 * feed can start while the screen is off (a timer
 * firing at night), and nothing lays out then — the
 * one-shot check gives up, and update() never retries
 * once the view exists. Judge on later ticks instead:
 * screen on, more than 2 s since addView, still no size
 * means the window never showed.
 */
fun shouldFailBallNotShown(
    nowMillis: Long,
    shownAtMillis: Long,
    screenInteractive: Boolean,
    width: Int,
    height: Int
): Boolean {
    if (!screenInteractive) return false
    if (shownAtMillis <= 0L) return false
    if (nowMillis - shownAtMillis < 2000L) return false
    return width == 0 || height == 0
}
