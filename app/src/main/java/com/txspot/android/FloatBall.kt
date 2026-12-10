package com.txspot.android

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import com.txspot.android.ui.theme.TXSpotTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** The overlay permission: true once the user opened it in system settings. */
fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

/** Intent for the system overlay-permission page for this app. */
fun overlayPermissionIntent(context: Context): Intent =
    Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}")
    )

/**
 * Flyme's per-app permission page, where the
 * "后台弹出界面" (background pop-up) switch lives.
 * This is a vendor-private intent, NOT a public API:
 * no official doc backs it, and a Flyme version may
 * rename the activity or stop exporting it — so the
 * caller must check resolveActivity first and fall
 * back to [appDetailsIntent]. Only the package name
 * goes in; nothing about the app is exposed.
 */
fun meizuPopupIntent(packageName: String): Intent =
    Intent("com.meizu.safe.security.SHOW_APPSEC").apply {
        setClassName("com.meizu.safe", "com.meizu.safe.security.AppSecActivity")
        putExtra("packageName", packageName)
    }

/** The system app-details page for this app. */
fun appDetailsIntent(packageName: String): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", packageName, null)
    }

/**
 * Open the page where the user flips Meizu's
 * "后台弹出界面" (background pop-up) switch (v1.0.12
 * F1): the ball is refused without it, and the
 * overlay permission alone is not enough. Tries the
 * Flyme permission page first, then the public app
 * details page (on Flyme it has a "权限管理" entry
 * leading to the same switch). Returns true when a
 * page actually opened; false when neither intent
 * resolves — the caller then says so instead of
 * going quiet. Never throws.
 */
fun openMeizuBackgroundPopupSettings(context: Context): Boolean {
    try {
        val meizu = meizuPopupIntent(context.packageName)
        if (meizu.resolveActivity(context.packageManager) != null) {
            context.startActivity(meizu)
            return true
        }
    } catch (_: Exception) {
    }
    try {
        val details = appDetailsIntent(context.packageName)
        if (details.resolveActivity(context.packageManager) != null) {
            context.startActivity(details)
            return true
        }
    } catch (_: Exception) {
    }
    return false
}

/** What the ball shows right now; recomposed only when this changes. */
data class FloatBallUi(
    val line: FloatBallLine,
    val name: String?,
    val speedMps: Double?,
    val startedAtMillis: Long,
    val pausedTotalMillis: Long,
    val pausedSinceMillis: Long,
    val isPaused: Boolean,
    val reversed: Boolean
)

private const val BALL_DP = 76f
/** The expanded card: wide, not tall (v1.0.21 F4) — the
 * three actions sit in one row of icon-only buttons. */
private const val CARD_DP = 300f
private const val EDGE_MARGIN_DP = 16f

/** The long-press ring takes this long to go once round the ball. */
private const val RING_MS = 1200L

/** Forward (green) vs backward (amber) on the dark glass. */
private val FORWARD_GREEN = Color(0xFF69F0AE)
private val BACKWARD_AMBER = Color(0xFFFFB74D)

/**
 * A ComposeView has no Activity to borrow a lifecycle
 * from, so the ball brings its own tiny owner. It walks
 * to RESUMED while the ball is on screen and to
 * DESTROYED when it is taken down.
 */
private class BallLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry
    fun handle(event: Lifecycle.Event) = registry.handleLifecycleEvent(event)

    /**
     * Attach the saved-state registry while the lifecycle
     * is still INITIALIZED. Attach alone does NOT
     * restore anything — it only hangs the Recreator
     * observer and the save hooks on the lifecycle, and
     * `isRestored` stays false. The restore is a
     * separate step ([performRestore]); without it the
     * first thing that consumes restored state throws
     * IllegalStateException out of
     * consumeRestoredStateForKey — that uncaught throw
     * in the recomposer killed the whole process on
     * v1.0.7, and START_STICKY restarted the service
     * straight into the same crash, so the app could
     * not be opened at all. Must run before any
     * lifecycle event.
     */
    fun attachSavedState() = savedStateRegistryController.performAttach()

    /**
     * Restore the saved-state registry: the step
     * v1.0.7.1 forgot. `performAttach` only registers;
     * nothing is restored until this runs, and the
     * registry's `isRestored` stays false — so the
     * Recreator (which consumes its key the moment
     * ON_CREATE is dispatched) and the first
     * composition's SaveableStateRegistry both throw
     * "You can consumeRestoredStateForKey only after
     * super.onCreate of corresponding component". That
     * was the ball's failure on every version up to
     * v1.0.19: the ball never showed at all, and the
     * 10 s retry failed the same way every time (v1.0.20
     * F2). The ball has no old state to restore, so
     * null — the same as a fresh Activity's
     * savedInstanceState. Must run after
     * [attachSavedState] and BEFORE the ON_CREATE
     * dispatch: the controller refuses to restore once
     * the lifecycle is STARTED, and the Recreator
     * consumes its key during ON_CREATE itself.
     */
    fun performRestore() = savedStateRegistryController.performRestore(null)
}

/**
 * The ball's third owner: Compose also wants a
 * ViewModelStoreOwner in the view tree (a ComponentActivity
 * normally supplies all three). The ball never uses a
 * ViewModel, but the owner must exist so nothing in the
 * composition has to guess.
 */
private class BallViewModelStoreOwner : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
}

/**
 * The desktop status ball (v1.0.7 F6): a dark glass
 * ball floating over other apps while a feed is running.
 * Owned by MockService — it lives exactly as long as
 * the feed.
 *
 * Single point: duration on top, pause/play in the
 * middle, long-press turns a white ring once round the
 * ball and then ends the feed. Route / marks: station
 * "第 N/M 站", speed, a direction arrow, and an expand
 * tab on the outer edge that opens a menu (duration,
 * pause, open app, end). Dragging moves the window;
 * the last position is kept in Prefs.
 */
class FloatBallManager(
    private val service: Service,
    private val onStop: () -> Unit,
    private val onTogglePause: () -> Unit,
    private val onOpenApp: () -> Unit
) {
    private val prefs = Prefs(service)
    private val windowManager =
        service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val density = service.resources.displayMetrics.density
    // The screen size the ball clamps against (v1.0.30
    // F1): a `val` here goes stale the moment the phone
    // turns — the service (and this manager) survive a
    // rotation, and nothing re-reads the metrics. The
    // refresh in update() keeps these current.
    private var screenW = service.resources.displayMetrics.widthPixels
    private var screenH = service.resources.displayMetrics.heightPixels

    /** The collapsed window: ball plus room for the ring. */
    private val containerPx = ((BALL_DP + 24f) * density).roundToInt()
    private val cardPx = (CARD_DP * density).roundToInt()
    private val marginPx = (EDGE_MARGIN_DP * density).roundToInt()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var uiState by mutableStateOf(
        FloatBallUi(FloatBallLine.Mocking, null, null, 0L, 0L, 0L, false, false)
    )
    private var expanded by mutableStateOf(false)

    /** True when the ball leans on the left half: tab on the left edge, menu opens right. */
    private var tabOnLeft by mutableStateOf(false)

    /** Ticks once a second while the ball is up, so the duration keeps moving. */
    private var tickNow by mutableStateOf(System.currentTimeMillis())

    /** Long-press ring progress: -1 = hidden, 0..1 = turning. */
    private var ringProgress by mutableStateOf(-1f)

    private var composeView: ComposeView? = null
    private var params: WindowManager.LayoutParams? = null
    private var owner: BallLifecycleOwner? = null
    private var tickerJob: Job? = null
    private var ringJob: Job? = null
    private var showCheckJob: Job? = null

    /** When the last open failed, for the 10 s retry back-off. */
    private var lastShowFailureMillis = 0L

    /**
     * When the current view went up (elapsedRealtime),
     * for the not-shown backstop (v1.0.10 F3). 0 when no
     * view is up.
     */
    private var shownAtMillis = 0L

    /** Anchor = top-left of the collapsed window, in screen pixels. */
    private var anchorX = -1
    private var anchorY = -1

    /**
     * A layout-pass re-clamp is already queued (v1.0.23
     * F1): the post in applyPosition runs once per
     * expand, so a view that never grows cannot queue
     * a re-clamp every frame forever.
     */
    private var expandedReclampPosted = false

    /** Push new content; shows the ball the first time it is called. */
    fun update(ui: FloatBallUi) {
        uiState = ui
        // A timer firing "开始模拟" tops a running walk
        // (established behavior): the feed flips to a
        // single point while this manager stays alive, so
        // an open walk card would linger over a feed with
        // no station and no direction — duration line
        // with a dangling "· ", speed "0.0 m/s", a
        // meaningless direction arrow. Fold it; the
        // window goes back on the anchor with it.
        if (shouldCollapseBallCard(expanded, ui.line)) collapse()
        // The screen size can change under a live ball
        // (v1.0.30 F1): the manager is built once per
        // feed and the service survives a rotation, so the
        // constructor's width/height go stale the moment
        // the phone turns. A ball parked at the right edge
        // in landscape (x past 2000) sits off-screen in
        // portrait (1080 wide), and nothing ever re-clamps
        // it — applyPosition only runs on drag/expand/
        // collapse, and the view still has size so the
        // not-shown backstop never fires. Re-read the
        // metrics on every feed tick and re-clamp when
        // they moved: a walk re-clamps within a second, a
        // single point within one feed interval (5–10 s).
        // Runs before the show path too, so the first
        // anchor uses the current size.
        val sizeChanged = refreshScreenSize()
        if (composeView == null) {
            // After a failed open, back off: retry at most
            // every 10 seconds, so a refusal (a vendor ROM
            // saying no to the window) does not churn a new
            // ComposeView on every tick — and the ball
            // appears on its own once the refusal is lifted.
            if (SystemClock.elapsedRealtime() - lastShowFailureMillis < 10_000L) return
            try {
                show()
            } catch (e: Exception) {
                failBall(e)
            }
            return
        }
        // Rotation re-clamp (v1.0.30 F1): the size moved
        // since the manager was built — pull the ball
        // (and the open card, through applyPosition)
        // back inside the new screen.
        if (sizeChanged) applyPosition()
        // Backstop for the 1.5 s show check (v1.0.10 F3):
        // the feed can start while the screen is off (a
        // timer firing at night) — the one-shot check
        // gives up then, and nothing would ever judge the
        // window again. On later ticks, with the screen
        // on and 2 s gone, a view with no size still
        // means it never showed: record it and retry.
        val view = composeView ?: return
        val power = service.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val interactive = power?.isInteractive ?: true
        if (shouldFailBallNotShown(
                SystemClock.elapsedRealtime(), shownAtMillis, interactive,
                view.width, view.height
            )
        ) {
            failBallWithMessage(
                service.getString(R.string.float_ball_error_not_shown)
            )
        }
    }

    /**
     * Show the ball. Any failure here must never kill the
     * service (and with it the whole app process): the
     * ball goes down and the reason is written down, so
     * the feed and the home screen keep working.
     */
    fun show() {
        if (composeView != null) return
        if (!canDrawOverlays(service)) return
        try {
            showUnsafe()
        } catch (e: Exception) {
            failBall(e)
        }
    }

    private fun showUnsafe() {
        val (x, y) = initialAnchor()
        anchorX = x
        anchorY = y
        tabOnLeft = anchorX + containerPx / 2 < screenW / 2
        val view = ComposeView(service)
        val ballOwner = BallLifecycleOwner()
        // Owners first, restore second, lifecycle to
        // RESUMED third, content last: the first
        // composition must run after the saved-state
        // registry is restored, or it throws. The order
        // is load-bearing (v1.0.20 F2): attach only
        // registers — performRestore(null) is what flips
        // isRestored, and it must land after attach and
        // BEFORE the ON_CREATE dispatch, because the
        // Recreator consumes its key the moment ON_CREATE
        // fires and the controller refuses to restore
        // once the lifecycle is STARTED. v1.0.7.1 added
        // the attach and stopped there, so every version
        // up to 1.0.19 threw
        // "consumeRestoredStateForKey only after
        // super.onCreate" on the very first show and the
        // ball never appeared.
        ballOwner.attachSavedState()
        ballOwner.performRestore()
        view.setViewTreeLifecycleOwner(ballOwner)
        view.setViewTreeSavedStateRegistryOwner(ballOwner)
        view.setViewTreeViewModelStoreOwner(BallViewModelStoreOwner())
        ballOwner.handle(Lifecycle.Event.ON_CREATE)
        ballOwner.handle(Lifecycle.Event.ON_START)
        ballOwner.handle(Lifecycle.Event.ON_RESUME)
        // No hand-rolled Recomposer here (v1.0.14 F1):
        // the ball used to bring its own
        // Recomposer(AndroidUiDispatcher.Main) and run it
        // in a Dispatchers.Main.immediate scope — but a
        // Recomposer's run loop needs a MonotonicFrameClock
        // in the calling coroutine's context, and that
        // dispatcher (a plain Handler wrapper) has none.
        // The framework's own WindowRecomposer adds
        // AndroidUiDispatcher.CurrentThread when the
        // context lacks a frame clock, so the standard
        // shape is to let ComposeView create its own
        // lifecycle-aware WindowRecomposer on attach:
        // owners first, lifecycle to RESUMED, content
        // last — exactly the proven overlay pattern.
        // The composition-ran probe (below) is reset
        // here, so a later failure can say whether the
        // content ever drew at all.
        prefs.floatBallComposedAtMillis = 0L
        view.setContent {
            TXSpotTheme {
                FloatBallContent(
                    ui = uiState,
                    expanded = expanded,
                    tabOnLeft = tabOnLeft,
                    tickNow = tickNow,
                    ringProgress = ringProgress,
                    onTogglePause = onTogglePause,
                    onToggleExpand = { toggleExpand() },
                    onCollapse = { collapse() },
                    onLongPress = { startRing() },
                    onPressEnd = { cancelRing() },
                    onStop = onStop,
                    onOpenApp = onOpenApp,
                    onDrag = { dx, dy -> moveBy(dx, dy) },
                    onDragEnd = { savePosition() },
                    onFirstComposed = {
                        prefs.floatBallComposedAtMillis =
                            System.currentTimeMillis()
                    }
                )
            }
        }
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
        }
        params = p
        // Assigned before addView on purpose: if the add
        // throws, the catch in show() can still tear the
        // view and the lifecycle down.
        composeView = view
        owner = ballOwner
        tickerJob = scope.launch {
            while (true) {
                tickNow = System.currentTimeMillis()
                delay(1000)
            }
        }
        // The permission may have been revoked between the
        // check and the add, or a vendor ROM may refuse
        // the overlay: that throws out to show(), which
        // takes the ball down and records why — the
        // feed itself is unaffected.
        windowManager.addView(view, p)
        // When this view went up, for the not-shown
        // backstop in update() (v1.0.10 F3).
        shownAtMillis = SystemClock.elapsedRealtime()
        // It is up: any earlier failure note is stale.
        prefs.floatBallLastError = ""
        prefs.floatBallLastErrorAtMillis = 0L
        // Some vendor ROMs accept the window and then never
        // show it — no exception at all. The code would
        // think the ball is up while nothing is on screen,
        // the error note would be cleared, and the retry
        // would never fire. If the view still has no size
        // 1.5 s after addView, it never got laid out: treat
        // it as a failed open so the 10 s retry and the
        // settings-page reason both work (v1.0.9 ball
        // follow-up). Skipped while the screen is off —
        // nothing lays out then, and that is not a refusal.
        showCheckJob?.cancel()
        showCheckJob = scope.launch {
            delay(1500)
            val shownView = composeView
            if (shownView == null) return@launch
            val power = service.getSystemService(Context.POWER_SERVICE)
                as? PowerManager
            if (power != null && !power.isInteractive) return@launch
            if (shownView.width == 0 || shownView.height == 0) {
                failBallWithMessage(
                    service.getString(R.string.float_ball_error_not_shown)
                )
            }
        }
    }

    /**
     * The ball failed to open: take it down and write down
     * why. The switch is deliberately NOT touched — the
     * try-catch already stops any crash, and switching it
     * off would hide a fixable refusal (a vendor ROM
     * saying no to the window) behind a switch the user
     * never touched. Settings shows the recorded reason,
     * and the next tick retries (backed off to 10 s).
     */
    private fun failBall(e: Exception) {
        failBallWithMessage(e.javaClass.simpleName + ": " + (e.message ?: ""))
    }

    /** Record a failure reason that is not an exception. */
    private fun failBallWithMessage(message: String) {
        try {
            hide()
        } catch (_: Exception) {
        }
        lastShowFailureMillis = SystemClock.elapsedRealtime()
        prefs.floatBallLastError = message
        prefs.floatBallLastErrorAtMillis = System.currentTimeMillis()
        // Audit (v1.0.11 F4): the ball only ever fails on
        // the overlay window — the reason goes in as the
        // detail, so the audit page can say why. The
        // composition probe (v1.0.14 F1) rides along:
        // "界面已合成" means the content drew but the
        // window still never showed (the system gate),
        // "界面没合成" means our own composition never
        // ran. The user-facing reason above stays clean.
        val composed = prefs.floatBallComposedAtMillis > 0L
        prefs.recordPermissionGateEvent(
            AUDIT_GATE_OVERLAY_BLOCKED, AUDIT_TRIGGER_BALL,
            message + " · " + service.getString(
                if (composed) R.string.audit_ball_composed
                else R.string.audit_ball_not_composed
            )
        )
    }

    fun hide() {
        // Tear-down must never throw: a dying ball must not
        // take the service down with it.
        try {
            hideUnsafe()
        } catch (_: Exception) {
            try {
                tickerJob?.cancel()
            } catch (_: Exception) {
            }
            try {
                // The ring job too: a ball that is dying
                // mid-ring must not call onStop() when the
                // ring finishes (v1.0.9 F5).
                ringJob?.cancel()
                ringJob = null
            } catch (_: Exception) {
            }
            try {
                showCheckJob?.cancel()
                showCheckJob = null
            } catch (_: Exception) {
            }
            composeView = null
            params = null
            owner = null
            tickerJob = null
            shownAtMillis = 0L
            expanded = false
        }
    }

    private fun hideUnsafe() {
        val view = composeView ?: return
        composeView = null
        params = null
        try {
            windowManager.removeView(view)
        } catch (_: Exception) {
        }
        owner?.handle(Lifecycle.Event.ON_PAUSE)
        owner?.handle(Lifecycle.Event.ON_STOP)
        owner?.handle(Lifecycle.Event.ON_DESTROY)
        owner = null
        tickerJob?.cancel()
        tickerJob = null
        shownAtMillis = 0L
        cancelRing()
        // A pending "did it show" check must not fire
        // after a deliberate hide and judge the next ball.
        showCheckJob?.cancel()
        showCheckJob = null
        // The framework's WindowRecomposer (v1.0.14 F1)
        // shuts itself down when the lifecycle hits
        // DESTROYED above; disposing the composition
        // here releases the content.
        try {
            view.disposeComposition()
        } catch (_: Exception) {
        }
        expanded = false
    }

    /**
     * Re-read the display size (v1.0.30 F1). The
     * application Resources track the current
     * configuration, so after a rotation this returns
     * the new width/height. True when either moved —
     * the caller then re-clamps the window. Density
     * does not change on a rotation of the same display,
     * so containerPx / cardPx / marginPx stay valid.
     */
    private fun refreshScreenSize(): Boolean {
        val metrics = service.resources.displayMetrics
        val w = metrics.widthPixels
        val h = metrics.heightPixels
        if (w == screenW && h == screenH) return false
        screenW = w
        screenH = h
        return true
    }

    private fun initialAnchor(): Pair<Int, Int> {
        val savedX = prefs.floatBallX
        val savedY = prefs.floatBallY
        val pair = if (savedX >= 0 && savedY >= 0) {
            savedX to savedY
        } else {
            // First show: right edge, about 30% down.
            (screenW - containerPx - marginPx) to (screenH * 0.30f).roundToInt()
        }
        return clampFloatBallPosition(
            pair.first, pair.second, screenW, screenH, containerPx, containerPx
        )
    }

    private fun moveBy(dx: Float, dy: Float) {
        anchorX += dx.roundToInt()
        anchorY += dy.roundToInt()
        applyPosition()
    }

    private fun savePosition() {
        prefs.floatBallX = anchorX
        prefs.floatBallY = anchorY
    }

    private fun toggleExpand() {
        expanded = !expanded
        applyPosition()
    }

    private fun collapse() {
        if (!expanded) return
        expanded = false
        applyPosition()
    }

    private fun applyPosition() {
        val view = composeView ?: return
        val p = params ?: return
        val clamped = clampFloatBallPosition(
            anchorX, anchorY, screenW, screenH, containerPx, containerPx
        )
        anchorX = clamped.first
        anchorY = clamped.second
        // The tab side follows the ball, but never flips
        // while the menu is open — the card would jump
        // sides mid-drag.
        if (!expanded) {
            tabOnLeft = anchorX + containerPx / 2 < screenW / 2
        }
        if (expanded) {
            // The card is wider and taller than the ball:
            // clamp the window itself, not the anchor, so
            // the XX and the buttons stay on screen
            // (v1.0.23 F1). The view is WRAP_CONTENT, so
            // its height is the card's once laid out; just
            // after expanding it still reports the folded
            // height, so estimate until the layout lands
            // and re-clamp once then.
            val cardH = if (view.height > containerPx) view.height
            else (200f * density).roundToInt()
            val pos = expandedBallWindowPosition(
                anchorX, anchorY, screenW, screenH,
                containerPx, cardPx, cardH, tabOnLeft
            )
            p.x = pos.first
            p.y = pos.second
            if (view.height <= containerPx && !expandedReclampPosted) {
                expandedReclampPosted = true
                view.post {
                    expandedReclampPosted = false
                    if (expanded) applyPosition()
                }
            }
        } else {
            p.x = anchorX
            p.y = anchorY
        }
        try {
            windowManager.updateViewLayout(view, p)
        } catch (_: Exception) {
        }
    }

    /**
     * The long-press ring: a white arc turning once round
     * the ball. Lift early and it vanishes; hold it to a
     * full turn and the feed ends.
     */
    private fun startRing() {
        if (expanded) return
        ringJob?.cancel()
        ringProgress = 0f
        ringJob = scope.launch {
            val start = SystemClock.uptimeMillis()
            while (true) {
                val progress =
                    ((SystemClock.uptimeMillis() - start).toFloat() / RING_MS)
                        .coerceIn(0f, 1f)
                ringProgress = progress
                if (progress >= 1f) {
                    onStop()
                    break
                }
                delay(16)
            }
        }
    }

    private fun cancelRing() {
        ringJob?.cancel()
        ringJob = null
        ringProgress = -1f
    }
}

/** The ball's station line, resolved to a string. */
@Composable
private fun ballLabelText(line: FloatBallLine): String = when (line) {
    FloatBallLine.Mocking -> ""
    is FloatBallLine.RouteStation ->
        stringResource(R.string.float_ball_station, line.number, line.total)
    is FloatBallLine.MarksIndex ->
        stringResource(R.string.float_ball_mark, line.number, line.total)
}

/** Connected duration, resolved to a string. */
@Composable
private fun ballDurationText(ui: FloatBallUi, tickNow: Long): String =
    stringResource(
        R.string.float_ball_duration,
        formatBallDuration(
            ballElapsedSeconds(
                tickNow, ui.startedAtMillis,
                ui.pausedTotalMillis, ui.pausedSinceMillis
            )
        )
    )

/** The white long-press ring: a 100° arc turning once round the ball. */
private fun DrawScope.drawRing(progress: Float) {
    if (progress < 0f) return
    val diameter = size.minDimension - 12.dp.toPx()
    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
    val startAngle = -90f + progress * 360f
    val bounds = Size(diameter, diameter)
    drawArc(
        Color.White.copy(alpha = 0.25f), startAngle, 100f, false,
        topLeft, bounds,
        style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
    )
    drawArc(
        Color.White.copy(alpha = 0.95f), startAngle, 100f, false,
        topLeft, bounds,
        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
    )
}

@Composable
private fun FloatBallContent(
    ui: FloatBallUi,
    expanded: Boolean,
    tabOnLeft: Boolean,
    tickNow: Long,
    ringProgress: Float,
    onTogglePause: () -> Unit,
    onToggleExpand: () -> Unit,
    onCollapse: () -> Unit,
    onLongPress: () -> Unit,
    onPressEnd: () -> Unit,
    onStop: () -> Unit,
    onOpenApp: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
    onFirstComposed: () -> Unit
) {
    // Composition-ran probe (v1.0.14 F1): fires once
    // when this content first draws, so a later
    // failure can say whether the interface ever drew
    // at all — the difference between "the window was
    // blocked by the system" and "our own composition
    // never ran". Runs in the composition's own scope,
    // so it only fires when composition really applied.
    LaunchedEffect(Unit) { onFirstComposed() }
    Box(
        modifier = Modifier.pointerInput(Unit) {
            detectDragGestures(
                onDragEnd = { onDragEnd() },
                onDrag = { _, dragAmount -> onDrag(dragAmount.x, dragAmount.y) }
            )
        }
    ) {
        AnimatedContent(
            targetState = expanded,
            transitionSpec = {
                // Expand / collapse is quick on purpose
                // (v1.0.21 F4): the old 200/150ms scale felt
                // slow — 120ms in, 100ms out, and a smaller
                // jump (0.90 instead of 0.85).
                (fadeIn(tween(120, easing = FastOutSlowInEasing)) +
                    scaleIn(
                        tween(120, easing = FastOutSlowInEasing),
                        initialScale = 0.90f
                    )) togetherWith
                    (fadeOut(tween(100)) +
                        scaleOut(tween(100), targetScale = 0.90f))
            },
            label = "floatBallExpand"
        ) { isExpanded ->
            if (isExpanded) {
                FloatBallCard(
                    ui = ui,
                    tickNow = tickNow,
                    onCollapse = onCollapse,
                    onTogglePause = onTogglePause,
                    onStop = onStop,
                    onOpenApp = onOpenApp
                )
            } else if (ui.line is FloatBallLine.Mocking) {
                FloatBallSingle(
                    ui = ui,
                    tickNow = tickNow,
                    ringProgress = ringProgress,
                    onTogglePause = onTogglePause,
                    onLongPress = onLongPress,
                    onPressEnd = onPressEnd
                )
            } else {
                FloatBallWalk(
                    ui = ui,
                    tabOnLeft = tabOnLeft,
                    ringProgress = ringProgress,
                    onToggleExpand = onToggleExpand,
                    onLongPress = onLongPress,
                    onPressEnd = onPressEnd
                )
            }
        }
    }
}

/**
 * The glass ball itself: radial highlight top-left
 * fading to near-black, a thin light rim, a soft
 * shadow. Deliberately richer than the flat reference
 * image: the highlight and rim are what sell the glass.
 */
@Composable
private fun BallCircle(content: @Composable ColumnScope.() -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(BALL_DP.dp)
            .shadow(
                10.dp, CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.45f)
            )
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF4A4A4E),
                            Color(0xFF1B1B1E),
                            Color(0xFF060607)
                        ),
                        center = Offset(size.width * 0.32f, size.height * 0.28f),
                        radius = size.minDimension * 0.85f
                    )
                )
            }
            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            content = content
        )
    }
}

/** Single point: duration on top, pause/play in the middle. */
@Composable
private fun FloatBallSingle(
    ui: FloatBallUi,
    tickNow: Long,
    ringProgress: Float,
    onTogglePause: () -> Unit,
    onLongPress: () -> Unit,
    onPressEnd: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size((BALL_DP + 24f).dp)
            .drawBehind { drawRing(ringProgress) }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTogglePause() },
                    onLongPress = { onLongPress() },
                    onPress = {
                        try {
                            awaitRelease()
                        } finally {
                            onPressEnd()
                        }
                    }
                )
            }
    ) {
        BallCircle {
            Text(
                text = formatBallDuration(
                    ballElapsedSeconds(
                        tickNow, ui.startedAtMillis,
                        ui.pausedTotalMillis, ui.pausedSinceMillis
                    )
                ),
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 11.sp,
                lineHeight = 12.sp,
                maxLines = 1
            )
            Icon(
                if (ui.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

/** Route / marks: station, speed, direction arrow, edge tab to expand. */
@Composable
private fun FloatBallWalk(
    ui: FloatBallUi,
    tabOnLeft: Boolean,
    ringProgress: Float,
    onToggleExpand: () -> Unit,
    onLongPress: () -> Unit,
    onPressEnd: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size((BALL_DP + 24f).dp)
            .drawBehind { drawRing(ringProgress) }
            .pointerInput(Unit) {
                detectTapGestures(
                    onLongPress = { onLongPress() },
                    onPress = {
                        try {
                            awaitRelease()
                        } finally {
                            onPressEnd()
                        }
                    }
                )
            }
    ) {
        BallCircle {
            Text(
                text = ballLabelText(ui.line),
                color = Color.White,
                fontSize = 11.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (ui.isPaused) {
                    stringResource(R.string.float_ball_paused)
                } else {
                    stringResource(
                        R.string.float_ball_speed_short,
                        "%.1f".format(ui.speedMps ?: 0.0)
                    )
                },
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 10.sp,
                lineHeight = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            WalkArrow(reversed = ui.reversed, paused = ui.isPaused)
        }
        // Expand tab on the outer edge: left edge when the
        // ball leans left, right edge when it leans right.
        // The chevron points where the card opens, not
        // where the tab sits (v1.0.73 F1): left tab opens
        // right, right tab opens left.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(if (tabOnLeft) Alignment.CenterStart else Alignment.CenterEnd)
                .offset(x = if (tabOnLeft) 2.dp else (-2).dp)
                .size(width = 20.dp, height = 34.dp)
                .background(Color(0xFF2A2A2E), RoundedCornerShape(10.dp))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                .clickable { onToggleExpand() }
        ) {
            Icon(
                if (tabOnLeft) Icons.Filled.ChevronRight else Icons.Filled.ChevronLeft,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * The direction arrow: right = forward (green), left =
 * backward (amber). It breathes gently — alpha 0.55 to
 * 1 over 1.2 seconds — and holds still while paused.
 */
@Composable
private fun WalkArrow(reversed: Boolean, paused: Boolean) {
    val infinite = rememberInfiniteTransition(label = "floatBallArrow")
    val pulse by infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(600, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "arrowAlpha"
    )
    Icon(
        if (reversed) Icons.Filled.ArrowBack else Icons.Filled.ArrowForward,
        contentDescription = null,
        tint = (if (reversed) BACKWARD_AMBER else FORWARD_GREEN)
            .copy(alpha = if (paused) 0.6f else pulse),
        modifier = Modifier.size(16.dp)
    )
}

/**
 * The expanded menu for a walk: duration, station,
 * direction, pause, open app, end — a wide card with
 * icon-only buttons (v1.0.21 F4). Tapping the card
 * itself (not a button) collapses it again, and so does
 * the XX at the top right.
 */
@Composable
private fun FloatBallCard(
    ui: FloatBallUi,
    tickNow: Long,
    onCollapse: () -> Unit,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
    onOpenApp: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(CARD_DP.dp)
            .shadow(
                10.dp, RoundedCornerShape(20.dp),
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.45f)
            )
            .background(Color(0xE6141417), RoundedCornerShape(20.dp))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
            .clickable { onCollapse() }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (ui.name != null) {
                Text(
                    text = ui.name,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            IconButton(
                onClick = onCollapse,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.collapse),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Text(
            text = ballDurationText(ui, tickNow) + " · " + ballLabelText(ui.line),
            color = Color.White.copy(alpha = 0.8f),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            WalkArrow(reversed = ui.reversed, paused = ui.isPaused)
            Text(
                text = stringResource(
                    if (ui.reversed) {
                        R.string.float_ball_backward
                    } else {
                        R.string.float_ball_forward
                    }
                ) + " · " + if (ui.isPaused) {
                    stringResource(R.string.float_ball_paused)
                } else {
                    stringResource(
                        R.string.float_ball_speed,
                        "%.1f".format(ui.speedMps ?: 0.0)
                    )
                },
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodyMedium
            )
        }
        // Icon-only actions, one row: pause / resume,
        // open the app, end the feed. The shapes say
        // what they do — no text (v1.0.21 F4). The stop
        // square is a different shape from the XX above,
        // so the two never get mixed up.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledIconButton(
                onClick = onTogglePause,
                modifier = Modifier.size(48.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Color(0xFF2A2A2E),
                    contentColor = Color.White
                )
            ) {
                Icon(
                    if (ui.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                    contentDescription = stringResource(
                        if (ui.isPaused) {
                            R.string.float_ball_resume
                        } else {
                            R.string.float_ball_pause
                        }
                    ),
                    modifier = Modifier.size(24.dp)
                )
            }
            FilledIconButton(
                onClick = onOpenApp,
                modifier = Modifier.size(48.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Color(0xFF2A2A2E),
                    contentColor = Color.White
                )
            ) {
                Icon(
                    Icons.Filled.OpenInNew,
                    contentDescription = stringResource(R.string.float_ball_open_app),
                    modifier = Modifier.size(24.dp)
                )
            }
            FilledIconButton(
                onClick = onStop,
                modifier = Modifier.size(48.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Color(0xFF2A2A2E),
                    contentColor = Color.White
                )
            ) {
                Icon(
                    Icons.Filled.Stop,
                    contentDescription = stringResource(R.string.float_ball_end),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}
