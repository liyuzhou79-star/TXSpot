package com.txspot.android

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.fragment.app.FragmentActivity
import com.txspot.android.ui.theme.TXSpotTheme

/** Six screens, no navigation library needed at this size. */
class MainActivity : FragmentActivity() {

    companion object {
        /**
         * True once this process has unlocked the app
         * (v1.0.64 F1). A process-level flag, not saved
         * state: a rebuild inside the same process keeps
         * it, a fresh process starts with false — which is
         * exactly the line between "rotation" and "fresh
         * start" that onCreate could not draw from the
         * saved bundle alone.
         */
        var unlockedInProcess = false
    }

    // App lock (v1.0.8 F9): kept on the activity so the
    // lifecycle callbacks can flip it. A fresh process
    // always starts locked when the lock is on; coming back
    // from the background locks by the auto-lock timeout.
    private val lockedState = mutableStateOf(false)
    private var backgroundAtMillis: Long = 0

    // The feed-died notification re-opens the app with
    // resume_last (v1.0.9 F1): kept on the activity (like
    // lockedState) because a tap can arrive through
    // onNewIntent while the activity is already alive —
    // a remember inside setContent would never see it.
    private val resumeLastState = mutableStateOf(false)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(wrapContextWithLanguage(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // (v1.0.64 F1): only a fresh process starts locked.
        // onCreate also runs on every rebuild inside the
        // same process (rotation, language switch, dark /
        // light switch), and the old unconditional read of
        // lockEnabled re-locked an already unlocked session
        // on each of those.
        lockedState.value = shouldLockAtStartup(
            Prefs(this).lockEnabled, unlockedInProcess
        )
        resumeLastState.value = intent.getBooleanExtra(EXTRA_RESUME_LAST, false)
        // Timers live in AlarmManager, not in prefs: a
        // force-stop wipes every alarm, and revoking the
        // exact-alarm grant cancels the exact ones, while
        // the switches in the list stay on (v1.0.54 F2).
        // Re-arm only the missing ones on every launch —
        // re-arming all would cancel an alarm that is
        // already pending. Expired one-offs get switched
        // off first, or their switches would stay on for
        // a timer that can never fire again.
        disableExpiredOneOffTimers(this)
        TimerScheduler.rearmMissing(this)
        setContent {
            TXSpotTheme {
                // Navigation + edit modes are rememberSaveable
                // (v1.0.21 F1): the manifest locks no
                // orientation, so a rotation rebuilds this
                // activity — plain remember dropped the user
                // back to home and silently cancelled a route
                // / marks / offline-region edit in progress.
                var screen by rememberSaveable { mutableStateOf("home") }
                // Route edit mode: long-pressing the map adds a
                // stop to the draft route instead of moving the
                // pin. Turned on from the dynamic route page's
                // "add stops on the map" button (route mode);
                // only lives for this run.
                var routeEditMode by rememberSaveable { mutableStateOf(false) }
                // Marks edit mode: the same idea for multi-mark
                // mode — a long-press adds a mark (up to 100)
                // instead of moving the pin. Turned on from the
                // dynamic route page's "add marks on the map"
                // button (marks mode); only lives for this run.
                var marksEditMode by rememberSaveable { mutableStateOf(false) }
                // Dynamic route mode (v1.1.38): which half of
                // the merged page the home button opens — the
                // last-used mode, route by default. Persisted
                // in Prefs (v1.1.44 F4): it used to live only
                // in memory, so a killed process always
                // reopened the route half.
                var dynamicMode by rememberSaveable {
                    mutableStateOf(Prefs(this@MainActivity).lastDynamicMode)
                }
                // Offline region pick mode: tapping the map adds
                // a point to the custom offline region instead
                // of moving the pin (v1.0.8 F8).
                var offlinePickMode by rememberSaveable { mutableStateOf(false) }
                // Opening Settings from the marks page jumps
                // straight to the disguise sub-page.
                var settingsDisguise by rememberSaveable { mutableStateOf(false) }
                // Opening Settings after drawing a region jumps
                // straight to the offline sub-page.
                var settingsOffline by rememberSaveable { mutableStateOf(false) }
                // A point picked on the Favorites / History page,
                // handed to the home screen to move the pin (and
                // maybe start mocking) when we navigate back.
                var pending by remember { mutableStateOf<PendingPoint?>(null) }
                // A whole walk picked on the favorites route tab,
                // handed to the home screen to start at once.
                var pendingWalk by remember { mutableStateOf<PendingWalk?>(null) }
                // The feed-died notification re-opens the app
                // with resume_last: replay the last feed config.
                // Read from the activity state (onCreate and
                // onNewIntent both write it), not from a
                // remember — a tap that arrives while the
                // activity is alive must still be seen
                // (v1.0.9 F1).
                val resumeLast by resumeLastState
                // Terms + what's new: shown once per version,
                // the first time the app opens after an update.
                var showTerms by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    if (Prefs(this@MainActivity).lastSeenVersion !=
                        BuildConfig.VERSION_NAME
                    ) {
                        showTerms = true
                    }
                }
                fun go(next: String) {
                    screen = next
                }
                // One place that changes the dynamic-route
                // mode (v1.1.44 F3): the page's segment flip,
                // the home button and the favorites load all
                // come through here, so the in-page mode and
                // the host's mode can never drift apart again
                // — and the choice is written to Prefs, so it
                // survives a killed process too.
                fun setDynamicMode(mode: String) {
                    dynamicMode = resolveDynamicMode(mode, dynamicMode)
                    Prefs(this@MainActivity).lastDynamicMode = dynamicMode
                }
                val locked by lockedState
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        // Leaving home slides the new page in
                        // from the right; coming back home slides
                        // it in from the left.
                        val inFrom = if (targetState != "home") 1 else -1
                        (slideInHorizontally(tween(250)) { it * inFrom } + fadeIn(tween(250)))
                            .togetherWith(
                                slideOutHorizontally(tween(250)) { -it * inFrom } +
                                    fadeOut(tween(250))
                            )
                    },
                    label = "screenSwitch"
                ) { current ->
                    when (current) {
                    "settings" -> SettingsScreen(
                        onBack = {
                            settingsDisguise = false
                            settingsOffline = false
                            go("home")
                        },
                        onLanguageChanged = { recreate() },
                        onOpenTimers = { go("timers") },
                        openDisguise = settingsDisguise,
                        openOffline = settingsOffline,
                        onPickOfflineRegion = {
                            offlinePickMode = true
                            settingsOffline = false
                            go("home")
                        }
                    )
                    "favorites" -> FavoritesScreen(
                        onBack = { go("home") },
                        onUsePoint = {
                            pending = it
                            go("home")
                        },
                        onStartWalk = {
                            pendingWalk = it
                            go("home")
                        },
                        onLoadWalk = { walk ->
                            val prefs = Prefs(this@MainActivity)
                            if (walk.kind == KIND_ROUTE) {
                                prefs.saveDraftRoute(walk.points)
                                prefs.draftSpeedMps = walk.disguise.speedMps
                                prefs.draftEndMode = walk.disguise.endMode
                                setDynamicMode(KIND_ROUTE)
                            } else {
                                prefs.saveDraftMarks(walk.points)
                                prefs.saveDisguiseSettings(walk.disguise)
                                setDynamicMode(KIND_MARKS)
                            }
                            go("dynamic")
                        }
                    )
                    "history" -> HistoryScreen(
                        onBack = { go("home") },
                        onUsePoint = {
                            pending = it
                            go("home")
                        }
                    )
                    "timers" -> TimerScreen(
                        onBack = { go("home") }
                    )
                    "audit" -> AuditScreen(
                        onBack = { go("home") }
                    )
                    // Shizuku gate (v1.0.34 F2): the shield
                    // opens the explanation page until
                    // Shizuku is installed, running and
                    // authorized; the gate page walks into
                    // the full audit page by itself once it
                    // is.
                    "auditGate" -> AuditGateScreen(
                        onEnterAudit = { go("audit") },
                        onBack = { go("home") }
                    )
                    "dynamic" -> DynamicRouteScreen(
                        initialMode = dynamicMode,
                        onBack = { go("home") },
                        onEditOnMap = {
                            if (dynamicMode == KIND_ROUTE) routeEditMode = true
                            else marksEditMode = true
                            go("home")
                        },
                        onOpenDisguise = {
                            settingsDisguise = true
                            go("settings")
                        },
                        onModeChange = { setDynamicMode(it) }
                    )
                    else -> MapScreen(
                        onOpenSettings = {
                            settingsDisguise = false
                            settingsOffline = false
                            go("settings")
                        },
                        onOpenFavorites = { go("favorites") },
                        onOpenHistory = { go("history") },
                        onOpenTimers = { go("timers") },
                        onOpenDynamic = { mode ->
                            setDynamicMode(mode)
                            go("dynamic")
                        },
                        onOpenAudit = {
                            // Shizuku gate (v1.0.34 F2): an
                            // authorized phone goes straight to
                            // the audit page (no flash of the
                            // gate page); anything else opens
                            // the explanation page.
                            if (readShizukuState(this@MainActivity) ==
                                ShizukuGateState.AUTHORIZED
                            ) {
                                go("audit")
                            } else {
                                go("auditGate")
                            }
                        },
                        routeEditMode = routeEditMode,
                        onRouteEditModeChange = { routeEditMode = it },
                        marksEditMode = marksEditMode,
                        onMarksEditModeChange = { marksEditMode = it },
                        dynamicMode = dynamicMode,
                        offlinePickMode = offlinePickMode,
                        onOfflinePickDone = { points ->
                            offlinePickMode = false
                            if (points != null) {
                                Prefs(this@MainActivity).saveOfflineCustomRegion(points)
                            }
                            settingsOffline = true
                            go("settings")
                        },
                        pendingPoint = pending,
                        onPendingConsumed = { pending = null },
                        pendingWalk = pendingWalk,
                        onPendingWalkConsumed = { pendingWalk = null },
                        resumeLast = resumeLast,
                        onResumeLastConsumed = { resumeLastState.value = false }
                    )
                    }
                }
                if (showTerms) {
                    TermsPopup(onDone = {
                        Prefs(this@MainActivity).lastSeenVersion =
                            BuildConfig.VERSION_NAME
                        showTerms = false
                    })
                }
                if (locked) {
                    LockScreen(onUnlocked = {
                        // (v1.0.64 F1): PIN and fingerprint both
                        // land here — one place marks this
                        // process unlocked, so a rebuild inside
                        // it no longer re-locks.
                        unlockedInProcess = true
                        lockedState.value = false
                    })
                }
            }
        }
    }

    /**
     * A tap on the feed-died notification while this
     * activity is already alive (backgrounded, or even
     * in the foreground when the notice fired) arrives
     * here, not in onCreate. Without this the resume_last
     * extra was silently dropped and the tap did nothing
     * at all (v1.0.9 F1).
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        resumeLastState.value = intent.getBooleanExtra(EXTRA_RESUME_LAST, false)
    }

    override fun onResume() {
        super.onResume()
        val prefs = Prefs(this)
        // Timers live in AlarmManager, not in prefs:
        // revoking the exact-alarm grant cancels the
        // scheduled exact alarms, and the system only
        // broadcasts on grant, never on revoke (v1.0.71
        // F1) — so a revoke while this process stays alive
        // (a running feed holds it in the foreground) left
        // every timer switched on in the list with no alarm
        // behind it until the next process start. Re-arm
        // the missing ones on every resume, the same pair
        // onCreate runs: rearmMissing only fills gaps and
        // never disturbs an alarm already pending delivery.
        disableExpiredOneOffTimers(this)
        TimerScheduler.rearmMissing(this)
        // Screenshots of this app go black while the switch is on.
        applyBlockScreenshots(this, prefs.blockScreenshots)
        // Back from the background: lock when the timeout says so.
        // backgroundAtMillis is 0 on the first resume after a
        // fresh start — shouldLock treats that as "lock", and
        // onCreate already locked it anyway. It is also 0 on the
        // first resume after a rebuild inside the same process
        // (rotation, language switch): the new instance never
        // went to the background, so there is no background
        // interval to judge — judging it would re-lock the
        // session the startup fix just preserved (v1.0.64 F1).
        // Only check when this instance really went away.
        if (prefs.lockEnabled && backgroundAtMillis > 0 &&
            shouldLock(System.currentTimeMillis(), backgroundAtMillis, prefs.autoLockSeconds)
        ) {
            unlockedInProcess = false
            lockedState.value = true
        }
    }

    override fun onStop() {
        super.onStop()
        backgroundAtMillis = System.currentTimeMillis()
        Prefs(this).lastBackgroundMillis = backgroundAtMillis
    }
}

/**
 * Apply the in-app screenshot block right now (v1.0.9
 * F3): the protection page calls this the moment the
 * switch flips, so a screenshot taken without leaving
 * the app is black too — onResume alone only applied
 * it on the next resume.
 */
fun applyBlockScreenshots(activity: Activity, block: Boolean) {
    try {
        if (block) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    } catch (_: Exception) {
    }
}
