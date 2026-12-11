package com.txspot.android

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline
import java.io.File

/**
 * Home screen: the map fills the screen, the controls float at
 * the bottom — zoom buttons and the bottom sheet in one
 * bottom-anchored column, so the sheet can never cover the
 * buttons above it. The sheet is a peek row when collapsed
 * (status + Start/Stop) and expands to the coordinates, the
 * status line and the shortcut grid. Marks the user pinned
 * stay drawn on the map with numbered bubbles; the mark being
 * fed right now turns green.
 */
/**
 * A marks walk waiting on the location permission dialog.
 * configId is the saved config it came from, if any
 * (v1.0.60 F1): it is marked used only once the walk
 * really starts, so it must survive the permission hold.
 */
private data class PendingMarksWalk(
    val points: List<LocationPoint>,
    val disguise: DisguiseSettings,
    val name: String,
    val configId: String? = null
)

/** A route walk waiting on the location permission dialog. */
private data class PendingRouteWalk(
    val stops: List<LocationPoint>,
    val speedMps: Double,
    val endMode: String,
    val name: String,
    val configId: String? = null
)

/** True when the app already holds a location permission. */
fun hasLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

/** What the Start button asks for: location (the hard gate
 * for a location foreground service) plus the notification
 * permission so the persistent notification can show. */
fun locationPermissions(): Array<String> {
    val list = mutableListOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        list.add(Manifest.permission.POST_NOTIFICATIONS)
    }
    return list.toTypedArray()
}

/**
 * Open the system developer options (v1.0.13 F2): the two
 * "go to settings" buttons on the map used to call
 * startActivity bare — a ROM with no page for this action
 * throws ActivityNotFoundException and the app crashes,
 * the same death as the media button in v1.0.10. Guarded
 * like the other settings jumps; a missing page says so
 * instead of going quiet.
 */
fun openDevSettings(context: Context) {
    var opened = false
    try {
        val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
            opened = true
        }
    } catch (_: Exception) {
    }
    if (!opened) {
        Toast.makeText(
            context,
            context.getString(R.string.open_settings_failed),
            Toast.LENGTH_SHORT
        ).show()
    }
}

/** Saver for the hand-drawn offline region (v1.0.21 F1):
 * the points survive a rotation, so a half-drawn region
 * is not lost when the pick mode itself is restored.
 * A VALUE saver (Saver<List<...>>, not
 * Saver<MutableState<...>>): with the state-holder form
 * the compiler picks the wrong rememberSaveable overload
 * and demands init return MutableState<MutableState<...>>
 * (CI caught this on the first 1.0.21 build). */
private val offlinePointsSaver = Saver<List<LocationPoint>, String>(
    save = { encodeLocationPoints(it) },
    restore = { decodeLocationPoints(it) }
)

/** Saver for the single-point start waiting on the location
 * permission dialog (v1.0.27 F1): the request survives a
 * rotation while the system dialog is up, so granting it
 * still starts the feed instead of silently dropping the
 * tap. Value form, like offlinePointsSaver above. */
private val pendingPointSaver = Saver<PendingPoint?, String>(
    save = { pending ->
        pending?.let {
            JSONObject().apply {
                put("point", encodeLocationPoint(it.point))
                it.name?.let { name -> put("name", name) }
                put("startAfter", it.startAfter)
            }.toString()
        }
    },
    restore = { json ->
        runCatching {
            val obj = JSONObject(json)
            val point = decodeLocationPoint(obj.optString("point"))
                ?: return@runCatching null
            PendingPoint(
                point = point,
                name = if (obj.has("name")) obj.optString("name") else null,
                startAfter = obj.optBoolean("startAfter", false)
            )
        }.getOrNull()
    }
)

/** Saver for the route walk waiting on the location
 * permission dialog (v1.0.27 F1). A decoded list under
 * two stops is a damaged record: restore null rather
 * than start a walk that cannot run. */
private val pendingRouteWalkSaver = Saver<PendingRouteWalk?, String>(
    save = { pending ->
        pending?.let {
            JSONObject().apply {
                put("stops", encodeStops(it.stops))
                put("speedMps", it.speedMps)
                put("endMode", it.endMode)
                put("name", it.name)
                it.configId?.let { id -> put("configId", id) }
            }.toString()
        }
    },
    restore = { json ->
        runCatching {
            val obj = JSONObject(json)
            val stops = decodeStops(obj.optString("stops"))
            if (stops.size < MIN_ROUTE_STOPS) return@runCatching null
            PendingRouteWalk(
                stops = stops,
                speedMps = obj.optDouble("speedMps", SPEED_WALK_MPS),
                endMode = obj.optString("endMode")
                    .takeIf { isValidEndMode(it) } ?: END_STOP,
                name = obj.optString("name"),
                configId = if (obj.has("configId")) obj.optString("configId") else null
            )
        }.getOrNull()
    }
)

/** Saver for the marks walk waiting on the location
 * permission dialog (v1.0.27 F1). An empty decoded point
 * list is a damaged record: restore null. */
private val pendingMarksWalkSaver = Saver<PendingMarksWalk?, String>(
    save = { pending ->
        pending?.let {
            JSONObject().apply {
                put("points", encodeStops(it.points))
                put("disguise", encodeDisguise(it.disguise))
                put("name", it.name)
                it.configId?.let { id -> put("configId", id) }
            }.toString()
        }
    },
    restore = { json ->
        runCatching {
            val obj = JSONObject(json)
            val points = decodeStops(obj.optString("points"))
            if (points.isEmpty()) return@runCatching null
            PendingMarksWalk(
                points = points,
                disguise = DisguiseSettings.fromJsonString(obj.optString("disguise")),
                name = obj.optString("name"),
                configId = if (obj.has("configId")) obj.optString("configId") else null
            )
        }.getOrNull()
    }
)

/**
 * Value saver (Saver<List<SearchResult>, String>, v1.0.37 F1):
 * the search box text already survived a rotation, but the
 * results list did not — the query stayed and the page
 * wrongly said "no results". A broken record restores empty.
 */
private val searchResultsSaver = Saver<List<SearchResult>, String>(
    save = { results ->
        JSONArray().apply {
            results.forEach { result ->
                put(
                    JSONObject().apply {
                        put("name", result.name)
                        put("detail", result.detail)
                        put("lat", result.point.latitude)
                        put("lon", result.point.longitude)
                    }
                )
            }
        }.toString()
    },
    restore = { json ->
        runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val point = LocationPoint(
                    obj.optDouble("lat"), obj.optDouble("lon")
                )
                if (!isValidPoint(point)) return@mapNotNull null
                SearchResult(
                    name = obj.optString("name"),
                    detail = obj.optString("detail"),
                    point = point
                )
            }
        }.getOrDefault(emptyList())
    }
)

/**
 * Value saver (Saver<ClosedResumeGates?, String>, v1.0.37 F1):
 * the resume-failed guide card used to vanish on rotation,
 * taking its retry buttons with it.
 */
private val closedResumeGatesSaver = Saver<ClosedResumeGates?, String>(
    save = { gates ->
        gates?.let {
            JSONObject().apply {
                put("mock", it.mockMissing)
                put("location", it.locationMissing)
            }.toString()
        }
    },
    restore = { json ->
        runCatching {
            val obj = JSONObject(json)
            ClosedResumeGates(
                mockMissing = obj.optBoolean("mock"),
                locationMissing = obj.optBoolean("location")
            )
        }.getOrNull()
    }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    onOpenSettings: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenTimers: () -> Unit,
    // Merged dynamic-route entry (v1.1.38): one button
    // opens the merged page in the given mode; the home
    // button passes the last-used mode back in.
    onOpenDynamic: (String) -> Unit,
    dynamicMode: String,
    onOpenAudit: () -> Unit,
    routeEditMode: Boolean,
    onRouteEditModeChange: (Boolean) -> Unit,
    marksEditMode: Boolean,
    onMarksEditModeChange: (Boolean) -> Unit,
    offlinePickMode: Boolean,
    onOfflinePickDone: (List<LocationPoint>?) -> Unit,
    pendingPoint: PendingPoint?,
    onPendingConsumed: () -> Unit,
    pendingWalk: PendingWalk?,
    onPendingWalkConsumed: () -> Unit,
    resumeLast: Boolean,
    onResumeLastConsumed: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    val scope = rememberCoroutineScope()
    val routeLineColor = MaterialTheme.colorScheme.outline.toArgb()
    val routeWalkedColor = MaterialTheme.colorScheme.primary.toArgb()
    val offlineFillColor = MaterialTheme.colorScheme.primary
        .copy(alpha = 0.15f).toArgb()
    val routeBubbleTextColor = MaterialTheme.colorScheme.onPrimary.toArgb()
    val greenColor = androidx.compose.ui.graphics.Color(0xFF2E7D32).toArgb()

    var point by remember { mutableStateOf(prefs.lastPoint()) }
    var mocking by remember { mutableStateOf(MockService.isRunning) }
    var mockingSince by remember { mutableStateOf<Long?>(null) }
    var mockingMinutes by remember { mutableStateOf(0) }
    // Whether the running feed is paused from the ball
    // (v1.0.59 F2): the service owns the pause, the home
    // screen only reads it — one second behind at most.
    // Plain remember: the tick re-reads the live value,
    // so a rotation never shows a stale pause.
    var paused by remember { mutableStateOf(false) }
    var mockSelected by remember { mutableStateOf(MockManager.isMockAppSelected(context)) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    // "Searching" survives a rotation too (v1.0.82 F1):
    // the query and the results already did, but the flag
    // did not — a search killed mid-flight by a rotation
    // came back as "nothing found" for a search that never
    // ran. The restart effect below re-runs it.
    var searching by rememberSaveable { mutableStateOf(false) }
    // The results survive a rotation with the query
    // (v1.0.37 F1): the box kept its text but the list
    // vanished, so the page wrongly said "no results".
    var searchResults by rememberSaveable(stateSaver = searchResultsSaver) {
        mutableStateOf<List<SearchResult>>(emptyList())
    }
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    // Whether the last search failed (no network, server
    // error): shown as its own line, not "nothing found"
    // (v1.0.45 F3). Saveable so the line survives a
    // rotation together with the empty result list.
    var searchFailed by rememberSaveable { mutableStateOf(false) }

    // Run one search for a query (v1.0.82 F1): the debounce,
    // the coordinate shortcut and the place search live here
    // once, so the text field and the rotation restart below
    // can never drift apart. Declared up here, before every
    // effect and lambda that calls it — a local function used
    // before its declaration does not compile.
    fun runSearch(query: String) {
        searchJob?.cancel()
        searching = true
        // The old failure line must go the moment a new
        // search starts (v1.0.56 F2): otherwise "searching…"
        // and "could not reach the server" sit on the screen
        // together until the new search finishes.
        searchFailed = false
        searchJob = scope.launch {
            delay(400)
            // The hint promises "or type latitude,longitude":
            // a coordinate jumps straight there, no network
            // needed (v1.0.45 F2).
            val coordinate = parseCoordinateQuery(query)
            if (coordinate != null) {
                searchResults = listOf(
                    SearchResult(
                        formatPoint(coordinate),
                        context.getString(R.string.search_coordinate),
                        coordinate
                    )
                )
                searchFailed = false
            } else {
                val results = searchPlaces(query)
                searchResults = results ?: emptyList()
                searchFailed = results == null
            }
            searching = false
        }
    }

    var showCoordinateDialog by rememberSaveable { mutableStateOf(false) }
    var tileLayer by remember { mutableStateOf(prefs.tileLayer) }
    var favorites by remember { mutableStateOf(prefs.favorites()) }
    // The last connected record (v1.0.32 F1): read at
    // startup, refreshed whenever a feed ends, so the
    // bottom sheet's "last connected" row never shows a
    // record from before the feed that just ran.
    var lastConnected by remember { mutableStateOf(prefs.lastConnected()) }
    var showNameDialog by rememberSaveable { mutableStateOf(false) }
    // Save the whole running walk as a walk config.
    var showWalkNameDialog by rememberSaveable { mutableStateOf(false) }
    // Follow lock: the map center follows the pin.
    // Map follow survives a rotation (v1.0.37 F1): it used
    // to unlock and stop following the pin on turn.
    // It also survives a killed process now (v1.1.45 L2):
    // the lock used to live only in memory, so re-entry
    // always came back unlocked.
    var followLocked by rememberSaveable { mutableStateOf(prefs.followLocked) }
    // Write the lock back whenever it flips, so re-entry
    // restores it. Also fires once at startup with the
    // restored value — a no-op write.
    LaunchedEffect(followLocked) {
        prefs.followLocked = followLocked
    }
    // Ball-failure banner (v1.0.13 F5): why the ball
    // did not show, refreshed on the 1-second tick
    // while a feed is running; the banner only shows
    // while mocking with the ball switch on.
    var ballError by remember { mutableStateOf("") }
    var ballErrorAt by remember { mutableStateOf(0L) }
    var ballEnabled by remember { mutableStateOf(prefs.floatBallEnabled) }
    var ballOverlayGranted by remember { mutableStateOf(canDrawOverlays(context)) }
    // Which failure the user already dismissed, as
    // "time|reason" — a new failure brings it back.
    // Survives a rotation (v1.0.21 F1): a dismissed
    // banner must not pop back up just because the
    // phone turned.
    var ballBannerDismissedKey by rememberSaveable { mutableStateOf("") }
    var walkConfigs by remember { mutableStateOf(prefs.walkConfigs()) }
    // A route walk waiting on the location permission dialog.
    var pendingRouteWalk by rememberSaveable(stateSaver = pendingRouteWalkSaver) {
        mutableStateOf<PendingRouteWalk?>(null)
    }
    // The bottom sheet: collapsed it is one peek row.
    // Survives a rotation (v1.0.21 F1).
    var bottomExpanded by rememberSaveable { mutableStateOf(false) }
    // A Start tap that arrived before the permission came back.
    var pendingStart by rememberSaveable(stateSaver = pendingPointSaver) {
        mutableStateOf<PendingPoint?>(null)
    }
    var pendingMarksWalk by rememberSaveable(stateSaver = pendingMarksWalkSaver) {
        mutableStateOf<PendingMarksWalk?>(null)
    }
    var showAutoStopDialog by rememberSaveable { mutableStateOf(false) }
    // First-start battery-whitelist guide, shown once.
    var showBatteryGuide by rememberSaveable { mutableStateOf(false) }
    // "Start in order" from the marks banner, waiting on
    // the GPS-may-pause confirm (v1.0.6 F3). Survives a
    // rotation (v1.0.37 F1): the dialog used to vanish
    // mid-confirm.
    var showMarksInterruptConfirm by rememberSaveable { mutableStateOf(false) }
    // Clear-marks confirm (v1.0.51): the map had no way to
    // clear marks at all before this version — the marks
    // page had one, but the marks are pinned here.
    var showClearMarksConfirm by rememberSaveable { mutableStateOf(false) }
    // The resume-failed guide card (v1.0.6): which gates
    // were closed when a "restart last setup" failed,
    // null = no card. Survives a rotation (v1.0.37 F1):
    // the card and its retry buttons used to vanish.
    var resumeGateFailure by rememberSaveable(stateSaver = closedResumeGatesSaver) {
        mutableStateOf<ClosedResumeGates?>(null)
    }
    // A permission request launched from that card: a grant
    // retries the resume on its own.
    var pendingResumeRetry by rememberSaveable { mutableStateOf(false) }
    // Whole minutes left until the auto-stop fires, null = none.
    var autoStopRemaining by remember { mutableStateOf<Int?>(null) }
    // The draft route, and the walk in progress (if any).
    var draftStops by remember { mutableStateOf(prefs.draftRoute()) }
    var routeWalking by remember { mutableStateOf(MockService.isRouteWalking) }
    var routeWalked by remember { mutableStateOf(MockService.routeDistanceCovered) }
    var routeTotal by remember { mutableStateOf(MockService.routeTotalLength) }
    var routeWalkName by remember { mutableStateOf(MockService.routeName) }
    var routeWalkStops by remember { mutableStateOf(MockService.routeStopsSnapshot) }
    // The draft marks, and the marks walk in progress (if any).
    var draftMarks by remember { mutableStateOf(prefs.draftMarks()) }
    // The hand-drawn offline region: points tapped on the
    // map in offline pick mode, closed on confirm.
    // Survives a rotation (v1.0.21 F1): the pick mode
    // itself is saved in MainActivity, so the points
    // already tapped must survive with it.
    var offlinePoints by rememberSaveable(stateSaver = offlinePointsSaver) {
        mutableStateOf<List<LocationPoint>>(emptyList())
    }
    // Signature of the offline polygon currently drawn.
    // Plain refs, not snapshot state: the AndroidView update
    // block writes them outside composition.
    val offlineOverlayState = remember { OfflineOverlayState() }
    var marksWalking by remember { mutableStateOf(MockService.isMarksWalking) }
    var marksWalked by remember { mutableStateOf(MockService.marksCovered) }
    var marksWalkStops by remember { mutableStateOf(MockService.marksStopsSnapshot) }
    var marksWalkName by remember { mutableStateOf(MockService.marksName) }
    var marksWalkIndex by remember { mutableStateOf(MockService.marksIndex) }
    var marksWalkReversed by remember { mutableStateOf(MockService.marksReversed) }
    var routeWalkReversed by remember { mutableStateOf(MockService.routeReversed) }
    // Whether the service has been seen walking in this
    // session (v1.0.21 F5): the "walk just ended" branch
    // below must only fire for a walk that was actually
    // observed running — a seeded display waiting on a
    // service that has not reported in yet is not an
    // ended walk. Plain remember: a rotation re-seeds
    // from the record, so the flags restart with it.
    var routeSeenWalking by remember { mutableStateOf(false) }
    var marksSeenWalking by remember { mutableStateOf(false) }
    // When the last resume attempt ran (v1.0.21 F5): the
    // stale-feed guard measures its grace from here, not
    // from the feed's original start — a service that is
    // merely starting must not look dead on its first tick.
    var resumedAtMillis by remember { mutableStateOf<Long?>(null) }
    // Signature of the route overlays currently drawn, so a
    // search keystroke does not rebuild them for nothing.
    // Plain refs, not snapshot state: the AndroidView update
    // block writes them outside composition.
    val routeOverlayState = remember { RouteOverlayState() }

    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var markerRef by remember { mutableStateOf<Marker?>(null) }

    // v1.1.14 F1: when our own code last moved the camera.
    // MapListener.onScroll cannot tell a programmatic
    // animateTo from the user's finger, so a scroll that
    // arrives inside the animation window is ignored.
    var lastProgrammaticAnimateAt by remember { mutableStateOf(0L) }

    /** Move the camera and remember we did (v1.1.14 F1). */
    fun animateMapTo(point: LocationPoint, zoom: Double? = null) {
        lastProgrammaticAnimateAt = System.currentTimeMillis()
        val controller = mapViewRef?.controller ?: return
        val geo = GeoPoint(point.latitude, point.longitude)
        if (zoom != null) controller.animateTo(geo, zoom, null)
        else controller.animateTo(geo)
    }

    fun toast(res: Int) {
        Toast.makeText(context, context.getString(res), Toast.LENGTH_SHORT).show()
    }

    /** Post the "feed died" notification once, if the feed died in the background. */
    fun maybeNotifyFeedDied() {
        val now = System.currentTimeMillis()
        val recordExists = prefs.activeMock() != null ||
            prefs.activeRouteWalk() != null || prefs.activeMarksWalk() != null
        val lastAlive = prefs.lastFeedAliveMillis
        if (shouldNotifyFeedDied(
                recordExists, MockService.isRunning, prefs.feedWasRunning,
                lastAlive, prefs.feedDiedNotifiedFor, now
            )
        ) {
            postFeedDiedNotification(context, diedMinutesAgo(lastAlive, now))
            prefs.feedDiedNotifiedFor = lastAlive
        }
    }

    /** Recheck in 15 seconds: a service that is merely restarting comes back on its own. */
    fun scheduleFeedDiedCheck() {
        scope.launch {
            delay(15_000)
            maybeNotifyFeedDied()
        }
    }

    // Seed the running-feed display from the persisted
    // record (v1.0.21 F5): the single source of truth on
    // re-entry. The service's live statics take over on the
    // next tick; until then the screen shows the feed that
    // is actually running — route and station included —
    // never the last hand-used point. Only the display is
    // seeded here; mocking itself is decided by
    // attemptResume / the polling branch below.
    fun applyRunningSeed(): RunningDisplaySeed? {
        val seed = runningDisplaySeed(
            prefs.activeMock(), prefs.activeRouteWalk(), prefs.activeMarksWalk()
        ) ?: return null
        mockingSince = seed.startedAtMillis
        when (seed.kind) {
            RunningDisplayKind.ROUTE -> {
                routeWalking = true
                routeWalkName = seed.name
                routeWalkStops = seed.stops
                routeWalked = seed.distanceMeters
                routeTotal = routeLengthMeters(seed.stops)
                routeWalkReversed = seed.reversed
                point = seed.currentPoint
                // Re-entering means seeing the running feed:
                // move the camera to where the walk is.
                animateMapTo(seed.currentPoint)
            }
            RunningDisplayKind.MARKS -> {
                marksWalking = true
                marksWalkName = seed.name
                marksWalkStops = seed.stops
                marksWalked = seed.distanceMeters
                marksWalkIndex = seed.index
                marksWalkReversed = seed.reversed
                point = seed.currentPoint
                animateMapTo(seed.currentPoint)
            }
            RunningDisplayKind.POINT -> {
                point = seed.currentPoint
                // Re-entering means seeing the running feed
                // (v1.1.44 F2): the route and marks branches
                // already move the camera here, the point
                // branch used to leave it where it was — a
                // feed in Singapore while the map still
                // showed Los Angeles.
                animateMapTo(seed.currentPoint)
            }
        }
        return seed
    }

    // The process may have been killed while a feed was
    // running: bring the persisted feed back so the home
    // screen never shows "not started" for a feed that is
    // supposed to be running. A feed the user stopped
    // leaves no record behind, so this never revives one.
    //
    // A body-level local function, not inline in the
    // effects: the same attempt runs at startup
    // (LaunchedEffect Unit) and again when resumeLast
    // flips true later — a tap on the feed-died
    // notification while the activity is already alive
    // (v1.0.9 F1).
    fun attemptResume() {
        if (!resumeLast && MockService.isRunning) return
        if (!MockService.isRunning) {
            when (val outcome = resumeFeedDetailed(context)) {
                is ResumeOutcome.Resumed -> {
                    mocking = true
                    mockingSince = outcome.startedAtMillis
                    resumedAtMillis = System.currentTimeMillis()
                    if (resumeLast) {
                        onResumeLastConsumed()
                        toast(R.string.feed_resumed)
                    }
                }
                is ResumeOutcome.GatesClosed -> {
                    // A gate closed after the feed died: the
                    // record is kept, so show the guide card
                    // instead of a bare toast — but only when
                    // the user actually asked to restart. A
                    // quiet auto-resume stays quiet.
                    if (resumeLast) {
                        onResumeLastConsumed()
                        // Audit (v1.0.11 F4): the resume the
                        // user asked for died on a gate.
                        prefs.recordPermissionGateEvent(
                            if (outcome.gates.mockMissing) AUDIT_GATE_MOCK_MISSING
                            else AUDIT_GATE_LOCATION_MISSING,
                            AUDIT_TRIGGER_RESUME
                        )
                        resumeGateFailure = outcome.gates
                    }
                }
                ResumeOutcome.NothingToResume,
                ResumeOutcome.Failed -> {
                    if (resumeLast) {
                        onResumeLastConsumed()
                        toast(R.string.feed_resume_failed)
                    }
                    // Nothing came back: if a record survived, the
                    // feed died in the background (or its gates
                    // closed). Say so after a short grace, unless
                    // the feed comes back on its own meanwhile.
                    if (prefs.activeMock() != null ||
                        prefs.activeRouteWalk() != null ||
                        prefs.activeMarksWalk() != null
                    ) {
                        scheduleFeedDiedCheck()
                    }
                }
            }
        } else if (resumeLast) {
            // Already running (it restarted on its own): the
            // restart request is satisfied.
            onResumeLastConsumed()
            mocking = true
        }
    }

    // System back while editing a route or marks leaves the
    // edit mode instead of closing the app; the banner has a
    // Done button too, but back is the handier way out.
    // Back in offline pick mode cancels the region.
    BackHandler(enabled = routeEditMode || marksEditMode || offlinePickMode) {
        if (routeEditMode) onRouteEditModeChange(false)
        else if (marksEditMode) onMarksEditModeChange(false)
        else if (offlinePickMode) {
            offlinePoints = emptyList()
            onOfflinePickDone(null)
        }
    }

    // Refresh the "mock app selected" flag every time the screen
    // comes back — the user may have just picked it in Settings.
    LaunchedEffect(Unit) {
        mockSelected = MockManager.isMockAppSelected(context)
        mocking = MockService.isRunning
        paused = MockService.isPaused
        favorites = prefs.favorites()
        // One-time migration: old templates and saved routes
        // become walk configs in the favorites route tab.
        // It only runs on an empty table (v1.0.69 F1): a
        // backup import can fill the table while the flag
        // is still false, and replacing it then would wipe
        // the imported configs. The flag is set either way,
        // so this never runs twice.
        if (shouldRunWalkConfigMigration(prefs.walkConfigsMigrated, prefs.walkConfigs())) {
            val migrated = migrateWalkConfigs(
                prefs.templates(), prefs.savedRoutes(),
                prefs.draftSpeedMps, prefs.draftEndMode,
                System.currentTimeMillis()
            )
            prefs.saveWalkConfigs(migrated)
        }
        prefs.walkConfigsMigrated = true
        walkConfigs = prefs.walkConfigs()
        draftStops = prefs.draftRoute()
        draftMarks = prefs.draftMarks()
        routeWalking = MockService.isRouteWalking
        marksWalking = MockService.isMarksWalking
        // Seed the display from the persisted running
        // record first (v1.0.21 F5), so the screen shows
        // the feed that is actually running while the
        // service is still starting.
        val runningSeed = applyRunningSeed()
        // Last connected (v1.0.32 F1): no feed is running
        // and the last one died or was stopped — show its
        // point instead of a stale last point, so re-entry
        // lands on the record that was connected, not the
        // first favorite. A running feed (seeded above)
        // always wins.
        if (runningSeed == null) {
            lastConnected = prefs.lastConnected()
            lastConnected?.let { record ->
                point = record.displayPoint()
                animateMapTo(record.displayPoint())
            }
        }
        // The process may have been killed while a feed was
        // running: bring the persisted feed back (the
        // attemptResume function above).
        attemptResume()
    }

    // A resume request that arrives after startup (the
    // notification tap while the activity is alive):
    // run the same attempt when the flag flips true.
    // resumeLastSeen stops the first composition from
    // running it a second time — LaunchedEffect(Unit)
    // above already handled a true flag at startup.
    var resumeLastSeen by remember { mutableStateOf(resumeLast) }
    LaunchedEffect(resumeLast) {
        if (resumeLast && !resumeLastSeen) attemptResume()
        resumeLastSeen = resumeLast
    }

    // A rotation killed the in-flight search (v1.0.82 F1):
    // the query and the "searching" line survived through
    // saveable, but the job died with the old composition —
    // restart it for the current query instead of showing
    // "nothing found" for a search that never ran. On a
    // fresh start searching is false, so this does nothing;
    // a finished or failed search leaves it false too.
    LaunchedEffect(Unit) {
        if (searching && searchQuery.isNotBlank()) {
            runSearch(searchQuery)
        }
    }

    // Returning from system settings (developer options,
    // app settings) does not rerun LaunchedEffect, so the
    // mock-app flag would stay stale: the guide card stays
    // up and Start stays disabled after the user just fixed
    // it (v1.0.6 F2). Refresh both flags on every resume.
    // The lifecycle comes from the host activity, so this
    // only needs lifecycle-common — no new dependency.
    val activity = context as? ComponentActivity
    DisposableEffect(activity) {
        val lifecycle = activity?.lifecycle ?: return@DisposableEffect onDispose {}
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                mockSelected = MockManager.isMockAppSelected(context)
                mocking = MockService.isRunning
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    // Minutes counter while mocking, plus the auto-stop
    // countdown and the route-walk position, refreshed on a
    // one-second tick so the pin follows the route instead
    // of jumping every 10 seconds.
    LaunchedEffect(mocking) {
        if (mocking) {
            val start = mockingSince ?: System.currentTimeMillis()
            if (mockingSince == null) mockingSince = start
            while (true) {
                val now = System.currentTimeMillis()
                mockingMinutes = ((now - start) / 60_000).toInt()
                // Paused (v1.0.59 F2): read the ball's pause
                // every second, like the ball switch and the
                // failure reason above — the status line
                // below shows it.
                paused = MockService.isPaused
                val stopAt = prefs.autoStopAtMillis
                autoStopRemaining = if (stopAt > 0) {
                    remainingMinutes(stopAt, now).takeIf { it > 0 }
                } else {
                    null
                }
                // Ball-failure banner (v1.0.13 F5): the
                // service records why the ball did not
                // show, so the map can say so while the
                // user is staring at it.
                ballError = prefs.floatBallLastError
                ballErrorAt = prefs.floatBallLastErrorAtMillis
                ballEnabled = prefs.floatBallEnabled
                ballOverlayGranted = canDrawOverlays(context)
                if (MockService.isMarksWalking) {
                    marksSeenWalking = true
                    marksWalking = true
                    marksWalked = MockService.marksCovered
                    marksWalkStops = MockService.marksStopsSnapshot
                    marksWalkName = MockService.marksName
                    marksWalkIndex = MockService.marksIndex
                    marksWalkReversed = MockService.marksReversed
                    MockService.currentMarksPoint?.let { walked ->
                        point = walked
                        markerRef?.let { marker ->
                            marker.position = GeoPoint(walked.latitude, walked.longitude)
                            mapViewRef?.invalidate()
                        }
                    }
                    if (followLocked) {
                        MockService.currentMarksPoint?.let { walked ->
                            animateMapTo(walked)
                        }
                    }
                } else if (marksWalking && marksSeenWalking) {
                    // The marks walk just ended (finished or
                    // stopped): keep the last fed point, then
                    // fall back to the idle state. The seen
                    // guard (v1.0.21 F5) stops a seeded
                    // display from being mistaken for an
                    // ended walk while the service has not
                    // reported in yet.
                    marksSeenWalking = false
                    marksWalking = false
                    marksWalked = 0.0
                    marksWalkStops = emptyList()
                    marksWalkName = null
                    marksWalkIndex = 0
                    marksWalkReversed = false
                    prefs.saveLastPoint(point)
                    mocking = MockService.isRunning
                    lastConnected = prefs.lastConnected()
                    scheduleFeedDiedCheck()
                } else if (MockService.isRouteWalking) {
                    routeSeenWalking = true
                    routeWalking = true
                    routeWalked = MockService.routeDistanceCovered
                    routeTotal = MockService.routeTotalLength
                    routeWalkName = MockService.routeName
                    routeWalkStops = MockService.routeStopsSnapshot
                    routeWalkReversed = MockService.routeReversed
                    MockService.currentRoutePoint?.let { walked ->
                        point = walked
                        markerRef?.let { marker ->
                            marker.position = GeoPoint(walked.latitude, walked.longitude)
                            mapViewRef?.invalidate()
                        }
                    }
                    if (followLocked) {
                        MockService.currentRoutePoint?.let { walked ->
                            animateMapTo(walked)
                        }
                    }
                } else if (routeWalking && routeSeenWalking) {
                    // The walk just ended (finished or
                    // stopped): keep the last walked point as
                    // the current point, then fall back to
                    // the idle state. The seen guard
                    // (v1.0.21 F5) stops a seeded display
                    // from being mistaken for an ended walk
                    // while the service has not reported
                    // in yet.
                    routeSeenWalking = false
                    routeWalking = false
                    routeWalked = 0.0
                    routeTotal = 0.0
                    routeWalkName = null
                    routeWalkStops = emptyList()
                    routeWalkReversed = false
                    prefs.saveLastPoint(point)
                    mocking = MockService.isRunning
                    lastConnected = prefs.lastConnected()
                    scheduleFeedDiedCheck()
                } else if (shouldClearStaleMocking(
                    MockService.isRunning,
                    // Grace runs from the resume attempt, not
                    // the feed's original start (v1.0.21 F5):
                    // a service that is merely starting must
                    // not look dead on its first tick. The
                    // minutes counter above still counts from
                    // the true start, so "connected for" does
                    // not reset on re-entry.
                    resumedAtMillis ?: start, now
                )) {
                    // The single-point feed ended on its own
                    // (auto-stop, watchdog, a timer stop) and
                    // the home screen was still showing it as
                    // running. Flipping mocking restarts this
                    // effect, whose else branch clears the
                    // counters.
                    mocking = false
                    lastConnected = prefs.lastConnected()
                    scheduleFeedDiedCheck()
                } else if (followLocked && MockService.isRunning) {
                    // Single-point feed, follow locked (v1.1.45
                    // L2): the fed point never moves, so the
                    // tick normally has nothing to do — but a
                    // drag inside the 2 s programmatic window
                    // (v1.1.14 F1) leaves the lock lit with the
                    // camera off the pin, and nothing ever
                    // repairs it. Re-center only when the
                    // camera is actually off the pin, so a
                    // deliberate drag after the window still
                    // unlocks instead of fighting the finger.
                    // Walks never reach this branch: their own
                    // branches above already re-center.
                    mapViewRef?.mapCenter?.let { center ->
                        val centerPoint = LocationPoint(center.latitude, center.longitude)
                        if (shouldRecenterForFollow(centerPoint, point)) {
                            animateMapTo(point)
                        }
                    }
                }
                delay(1_000)
            }
        } else {
            mockingSince = null
            mockingMinutes = 0
            paused = false
            autoStopRemaining = null
            routeWalking = false
            marksWalking = false
            followLocked = false
            // A feed can start outside this screen — a timer
            // firing, a boot resume, a START_STICKY restart —
            // and none of the refresh points above runs while
            // the home screen is already open and idle. Poll
            // for it, so the status line and the Start/Stop
            // button catch up within two seconds instead of
            // waiting for the next resume (v1.0.7 F2). Only
            // volatile flags and the persisted record are read
            // here; flipping mocking restarts this effect into
            // the tick loop, which ends the polling. The record
            // has to exist too: right after a manual stop the
            // service may still read as running for a moment,
            // and adopting that would flash "mocking" back on.
            while (true) {
                delay(2_000)
                // Keep the "last connected" row fresh while
                // idle (v1.0.32 F1): a timer stop or an
                // outside stop changes the record behind
                // this screen's back.
                lastConnected = prefs.lastConnected()
                if (MockService.isRunning) {
                    val startedAt = prefs.activeMock()?.startedAtMillis
                        ?: prefs.activeRouteWalk()?.startedAt
                        ?: prefs.activeMarksWalk()?.startedAt
                    if (startedAt != null) {
                        mockingSince = startedAt
                        mocking = true
                        resumedAtMillis = System.currentTimeMillis()
                        // The record may have moved on while
                        // the screen was idle: re-seed the
                        // display (v1.0.21 F5).
                        applyRunningSeed()
                    }
                }
            }
        }
    }

    fun moveMarkerTo(newPoint: LocationPoint, animate: Boolean) {
        // While a walk is running the pin belongs to the
        // walk: moving it by hand used to silently kill the
        // walk and switch to a single-point feed. Hold the
        // pin and say why; Stop first, then move.
        if (MockService.isMarksWalking || MockService.isRouteWalking) {
            Toast.makeText(
                context,
                context.getString(R.string.walk_pin_locked),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        // Drawing an offline region (v1.1.14 F2): the map
        // is a canvas, not the pin. Single-tap and
        // long-press already divert in pick mode; this
        // covers the search-result / coordinate / favorites
        // handoff paths that call moveMarkerTo — a jump to
        // look at a place must not move the pin or
        // re-point a running feed. Camera only.
        if (offlinePickMode) {
            animateMapTo(newPoint)
            return
        }
        point = newPoint
        prefs.saveLastPoint(newPoint)
        markerRef?.let { marker ->
            marker.position = GeoPoint(newPoint.latitude, newPoint.longitude)
            mapViewRef?.invalidate()
        }
        if (animate || followLocked) {
            // Follow lock means the screen center stays on
            // the pin (v1.0.82 F2): a hand-moved pin must
            // pull the map with it, or the button would
            // still claim "locked" while the pin sits
            // off-center. Walks return above, so this only
            // ever fires for a single-point feed.
            animateMapTo(newPoint)
        }
        // If a feed is already running, the pin and the feed must
        // never disagree: re-point the service at the new point.
        // Pass the feed's true start time along (v1.0.25 F1):
        // without it MockService.start defaults startedAt to
        // now, and "connected since" resets to 00:00 on every
        // pin move. mockingSince is that start time; null only
        // when no feed is really running, where now is right.
        if (mocking) {
            MockService.start(context, newPoint, mockingSince ?: System.currentTimeMillis())
        }
    }

    /** Remember a point the user actually used, newest first. */
    fun recordUse(usedPoint: LocationPoint, name: String?) {
        val now = System.currentTimeMillis()
        val entry = newSavedPlace(
            name ?: formatPoint(usedPoint),
            usedPoint,
            now
        ).copy(lastUsedAt = now)
        prefs.saveHistory(recordHistory(prefs.history(), entry, now))
    }

    // The single place that actually starts a feed, used by
    // both the Start button and the permission callback, so
    // the two paths can never drift apart. Applies the
    // default auto-stop length when no per-session one is set.
    fun beginMocking(mockPoint: LocationPoint, name: String?) {
        val now = System.currentTimeMillis()
        // Drop an already-past auto-stop time left behind by
        // a reboot first: otherwise the default below is
        // skipped and the new feed dies on its first tick.
        prefs.autoStopAtMillis = sanitizeAutoStopMillis(prefs.autoStopAtMillis, now)
        MockService.start(context, mockPoint, name = name)
        // The feed starts at mockPoint, which the restart
        // row can pick far from the pin the user just moved
        // to (v1.0.97 F1): the pin and the camera used to
        // stay behind, so the map showed the old point while
        // the phone was feeding the new one. The one-second
        // tick only re-points the pin for marks / route
        // walks; a single-point feed has no such sync.
        if (!samePlace(point, mockPoint)) {
            point = mockPoint
            markerRef?.let { marker ->
                marker.position = GeoPoint(mockPoint.latitude, mockPoint.longitude)
                mapViewRef?.invalidate()
            }
        }
        // Starting a feed always moves the camera to the
        // fed point (v1.1.44 F2): the pin can already sit
        // on the mock point while the camera is somewhere
        // else entirely — the old code only moved the
        // camera when the pin moved, so Start left the
        // map in Los Angeles while the phone fed Singapore.
        animateMapTo(mockPoint)
        mocking = true
        mockingSince = now
        // A deadline the previous feed got from the
        // default is replaced with a fresh one (v1.1.2
        // F1); only a deadline the user set by hand in
        // the home dialog survives a feed change.
        val (freshStopAt, freshFromDefault) = freshAutoStopAtMillis(
            prefs.autoStopAtMillis, prefs.autoStopFromDefault,
            prefs.defaultAutoStopMinutes, now
        )
        prefs.autoStopAtMillis = freshStopAt
        prefs.autoStopFromDefault = freshFromDefault
        recordUse(mockPoint, name)
        // First successful start: point at the battery
        // whitelist once, so the system does not kill the
        // feed later. The feed is already running; the
        // dialog never blocks it.
        if (!prefs.batteryGuideShown) {
            prefs.batteryGuideShown = true
            showBatteryGuide = true
        }
        hapticHeavy(context)
    }

    // The single place that starts a marks walk from the map:
    // the marks-mode Start button and the banner button share
    // it, so the two paths can never drift apart. This is the
    // fix for "marked points, tapped Start, nothing walked":
    // the home Start button used to feed only the single pin,
    // and the marks walk had no entry here at all.
    fun beginMarksWalk(request: PendingMarksWalk) {
        val now = System.currentTimeMillis()
        prefs.autoStopAtMillis = sanitizeAutoStopMillis(prefs.autoStopAtMillis, now)
        MockService.startMarks(
            context, "draft", request.name,
            request.points, request.disguise
        )
        mocking = true
        mockingSince = now
        // A deadline the previous feed got from the
        // default is replaced with a fresh one (v1.1.2
        // F1); only a deadline the user set by hand in
        // the home dialog survives a feed change.
        val (freshStopAt, freshFromDefault) = freshAutoStopAtMillis(
            prefs.autoStopAtMillis, prefs.autoStopFromDefault,
            prefs.defaultAutoStopMinutes, now
        )
        prefs.autoStopAtMillis = freshStopAt
        prefs.autoStopFromDefault = freshFromDefault
        recordUse(request.points.first(), request.name)
        // Only now has the walk really started (v1.0.60
        // F1): the favorites page used to mark the config
        // used the moment "Start" was tapped, even when the
        // mock-app or location gate refused it and nothing
        // walked. A draft start carries no config id — a
        // walk loaded from favorites and then started from
        // the map falls back to matching by kind + points
        // (v1.0.88 F1), so it is marked too.
        if (request.configId != null) {
            prefs.saveWalkConfigs(markWalkConfigUsed(prefs.walkConfigs(), request.configId, now))
        } else {
            prefs.saveWalkConfigs(
                markWalkConfigUsedForWalk(
                    prefs.walkConfigs(), KIND_MARKS, request.points, now
                )
            )
        }
        onMarksEditModeChange(false)
        if (!prefs.batteryGuideShown) {
            prefs.batteryGuideShown = true
            showBatteryGuide = true
        }
        hapticHeavy(context)
        toast(R.string.marks_started)
    }

    // The single place that starts a route walk from the map:
    // the favorites route tab and the route page share it.
    fun beginRouteWalk(request: PendingRouteWalk) {
        val now = System.currentTimeMillis()
        prefs.autoStopAtMillis = sanitizeAutoStopMillis(prefs.autoStopAtMillis, now)
        MockService.startRoute(
            context, "saved", request.name,
            request.stops, request.speedMps, request.endMode
        )
        mocking = true
        mockingSince = now
        // A deadline the previous feed got from the
        // default is replaced with a fresh one (v1.1.2
        // F1); only a deadline the user set by hand in
        // the home dialog survives a feed change.
        val (freshStopAt, freshFromDefault) = freshAutoStopAtMillis(
            prefs.autoStopAtMillis, prefs.autoStopFromDefault,
            prefs.defaultAutoStopMinutes, now
        )
        prefs.autoStopAtMillis = freshStopAt
        prefs.autoStopFromDefault = freshFromDefault
        recordUse(request.stops.first(), request.name)
        // Only now has the walk really started (v1.0.60
        // F1): see beginMarksWalk above — a refused start
        // must not refresh the config's "last used" time.
        // A draft start carries no config id; a walk
        // loaded from favorites and then started from the
        // map falls back to matching by kind + stops
        // (v1.0.88 F1).
        if (request.configId != null) {
            prefs.saveWalkConfigs(markWalkConfigUsed(prefs.walkConfigs(), request.configId, now))
        } else {
            prefs.saveWalkConfigs(
                markWalkConfigUsedForWalk(
                    prefs.walkConfigs(), KIND_ROUTE, request.stops, now
                )
            )
        }
        if (!prefs.batteryGuideShown) {
            prefs.batteryGuideShown = true
            showBatteryGuide = true
        }
        hapticHeavy(context)
        toast(R.string.route_started)
    }

    // Retry the last feed after the user fixed a gate from
    // the resume-failed guide card (v1.0.6). Re-reads the
    // mock-app flag live: coming back from developer
    // settings does not rerun LaunchedEffect, so the card
    // cannot trust the stale state. Declared before
    // permissionLauncher — its callback calls this.
    fun retryResume() {
        mockSelected = MockManager.isMockAppSelected(context)
        when (val outcome = resumeFeedDetailed(context)) {
            is ResumeOutcome.Resumed -> {
                resumeGateFailure = null
                mocking = true
                mockingSince = outcome.startedAtMillis
                toast(R.string.feed_resumed)
            }
            is ResumeOutcome.GatesClosed -> {
                // Audit (v1.0.11 F4): the resume retry the
                // user tapped died on a gate.
                prefs.recordPermissionGateEvent(
                    if (outcome.gates.mockMissing) AUDIT_GATE_MOCK_MISSING
                    else AUDIT_GATE_LOCATION_MISSING,
                    AUDIT_TRIGGER_RESUME
                )
                resumeGateFailure = outcome.gates
            }
            ResumeOutcome.NothingToResume,
            ResumeOutcome.Failed -> {
                resumeGateFailure = null
                toast(R.string.feed_resume_failed)
            }
        }
    }

    // Declared after beginMocking / beginMarksWalk: the
    // callback calls them, and a local fun cannot be seen
    // from a val declared before it.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val locationGranted =
            result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        // Audit (v1.0.11 F4): the request went out and the
        // callback knows the outcome at once — location and
        // notification are asked together on Android 13+.
        prefs.recordPermissionRequest(
            AUDIT_PERMISSION_LOCATION, locationGranted
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            prefs.recordPermissionRequest(
                AUDIT_PERMISSION_NOTIFICATION,
                result[Manifest.permission.POST_NOTIFICATIONS] == true
            )
        }
        val pending = pendingStart
        pendingStart = null
        val pendingMarks = pendingMarksWalk
        pendingMarksWalk = null
        val pendingRoute = pendingRouteWalk
        pendingRouteWalk = null
        val retryResumePending = pendingResumeRetry
        pendingResumeRetry = false
        when {
            locationGranted && retryResumePending -> retryResume()
            locationGranted && pendingMarks != null -> beginMarksWalk(pendingMarks)
            locationGranted && pendingRoute != null -> beginRouteWalk(pendingRoute)
            locationGranted && pending != null -> beginMocking(pending.point, pending.name)
            pendingMarks != null || pendingRoute != null || pending != null ||
                retryResumePending -> {
                // The start (or resume retry) the user asked
                // for died on the location gate.
                prefs.recordPermissionGateEvent(
                    AUDIT_GATE_LOCATION_MISSING,
                    if (retryResumePending) AUDIT_TRIGGER_RESUME
                    else AUDIT_TRIGGER_START
                )
                toast(R.string.location_permission_needed)
            }
        }
    }

    /** Start a route walk from the map, through both gates. */
    fun startRouteWalk(stops: List<LocationPoint>, speedMps: Double, endMode: String, name: String, configId: String? = null) {
        if (stops.size < MIN_ROUTE_STOPS) {
            toast(R.string.route_need_two_stops)
            return
        }
        if (!mockSelected) {
            // Audit (v1.0.11 F4): the walk the user asked
            // for died on the mock-app gate.
            prefs.recordPermissionGateEvent(
                AUDIT_GATE_MOCK_MISSING, AUDIT_TRIGGER_START
            )
            toast(R.string.route_need_mock_app)
            return
        }
        if (!hasLocationPermission(context)) {
            pendingRouteWalk = PendingRouteWalk(stops, speedMps, endMode, name, configId)
            permissionLauncher.launch(locationPermissions())
            return
        }
        beginRouteWalk(PendingRouteWalk(stops, speedMps, endMode, name, configId))
    }

    fun startMocking(mockPoint: LocationPoint = point, name: String? = null) {
        if (!mockSelected) {
            // Audit (v1.0.11 F4): the start the user asked
            // for died on the mock-app gate.
            prefs.recordPermissionGateEvent(
                AUDIT_GATE_MOCK_MISSING, AUDIT_TRIGGER_START
            )
            // Say so out loud (v1.0.59 F1): the route and
            // marks starts toast the same line, but this
            // one used to die silently — the "restart last
            // connected" button has no enabled gate, so a
            // tap did nothing at all.
            toast(R.string.route_need_mock_app)
            return
        }
        // Android 12+: a location foreground service without a
        // location permission dies in startForeground() with a
        // SecurityException. Ask first, start only once granted.
        if (!hasLocationPermission(context)) {
            pendingStart = PendingPoint(mockPoint, name, true)
            permissionLauncher.launch(locationPermissions())
            return
        }
        beginMocking(mockPoint, name)
    }

    /**
     * The name a draft marks walk starts under (v1.0.92
     * F1): same name-drop as the route page — a walk
     * loaded from favorites carries no name into the
     * draft, so the banner starts used to show the first
     * mark's coordinates in history and the notification.
     * Match by kind + points; an edited draft keeps the
     * coordinates.
     */
    fun draftMarksWalkName(): String =
        walkConfigNameForWalk(prefs.walkConfigs(), KIND_MARKS, draftMarks)
            ?: formatPoint(draftMarks.first())

    /** Start a marks walk from the map, through both gates. */
    fun startMarksWalk(points: List<LocationPoint>, disguise: DisguiseSettings, name: String, configId: String? = null) {
        if (points.isEmpty()) {
            toast(R.string.marks_need_one)
            return
        }
        if (!mockSelected) {
            // Audit (v1.0.11 F4): the walk the user asked
            // for died on the mock-app gate.
            prefs.recordPermissionGateEvent(
                AUDIT_GATE_MOCK_MISSING, AUDIT_TRIGGER_START
            )
            toast(R.string.route_need_mock_app)
            return
        }
        if (!hasLocationPermission(context)) {
            pendingMarksWalk = PendingMarksWalk(points, disguise, name, configId)
            permissionLauncher.launch(locationPermissions())
            return
        }
        beginMarksWalk(PendingMarksWalk(points, disguise, name, configId))
    }

    // Restart the last connected record (v1.0.32 F1):
    // one tap, no digging through favorites. The three
    // start functions below are the same ones the Start
    // button and the favorites page use, so the mock-app
    // and location gates and the battery guide all still
    // apply.
    fun restartLastConnected() {
        val record = lastConnected ?: return
        when (record.kind) {
            LAST_CONNECTED_ROUTE -> {
                if (record.points.size < MIN_ROUTE_STOPS) return
                startRouteWalk(
                    record.points, record.speedMps, record.endMode,
                    record.name ?: formatPoint(record.displayPoint())
                )
            }
            LAST_CONNECTED_MARKS -> {
                startMarksWalk(
                    record.points, record.disguise,
                    record.name ?: formatPoint(record.displayPoint())
                )
            }
            else -> {
                startMocking(record.displayPoint(), record.name)
            }
        }
    }

    fun stopMocking() {
        MockService.stop(context)
        mocking = false
        lastConnected = prefs.lastConnected()
        prefs.autoStopAtMillis = 0L
        hapticHeavy(context)
    }

    /** The bottom-sheet save button: a point when idle, the whole walk while walking. */
    fun toggleFavoriteCurrent() {
        if (marksWalking || routeWalking) {
            showWalkNameDialog = true
            return
        }
        val existing = favorites.firstOrNull { samePlace(it.point, point) }
        if (existing != null) {
            favorites = removeFavorite(favorites, existing.id)
            prefs.saveFavorites(favorites)
            toast(R.string.favorite_removed)
            return
        }
        showNameDialog = true
    }

    /** Save the walk in progress as a walk config, under the name the user typed. */
    fun saveCurrentWalkConfig(name: String) {
        val now = System.currentTimeMillis()
        val config: WalkConfig? = if (routeWalking) {
            val active = prefs.activeRouteWalk()
            val points = routeWalkStops.ifEmpty { active?.stops ?: emptyList() }
            if (points.isEmpty()) {
                null
            } else {
                newWalkConfig(
                    name, KIND_ROUTE, points,
                    routeDisguise(
                        active?.speedMps ?: MockService.routeSpeedMps,
                        active?.endMode ?: END_STOP
                    ),
                    now
                )
            }
        } else if (marksWalking) {
            val active = prefs.activeMarksWalk()
            val points = marksWalkStops.ifEmpty { active?.points ?: emptyList() }
            if (points.isEmpty()) {
                null
            } else {
                newWalkConfig(
                    name, KIND_MARKS, points,
                    active?.disguise ?: prefs.disguiseSettings(),
                    now
                )
            }
        } else {
            null
        }
        if (config == null) {
            toast(R.string.fav_walk_nothing)
            return
        }
        if (walkConfigs.any { it.kind == config.kind && sameWalkPoints(it.points, config.points) }) {
            toast(R.string.fav_walk_already)
            return
        }
        val updated = addWalkConfig(walkConfigs, config)
        if (updated == null) {
            toast(R.string.walk_config_full)
        } else {
            walkConfigs = updated
            prefs.saveWalkConfigs(updated)
            toast(R.string.fav_walk_saved)
        }
    }


    // A point handed back from the Favorites / History page.
    // While a walk is running the handoff is refused whole:
    // moveMarkerTo alone would hold the pin, but the start
    // after it would still kill the walk (v1.0.4 F2).
    LaunchedEffect(pendingPoint) {
        pendingPoint?.let { pending ->
            if (MockService.isMarksWalking || MockService.isRouteWalking) {
                toast(R.string.walk_add_locked)
            } else {
                moveMarkerTo(pending.point, true)
                if (pending.startAfter) {
                    startMocking(pending.point, pending.name)
                }
            }
            onPendingConsumed()
        }
    }

    // A walk handed back from the favorites route tab.
    LaunchedEffect(pendingWalk) {
        pendingWalk?.let { walk ->
            if (walk.kind == KIND_ROUTE) {
                startRouteWalk(
                    walk.points, walk.disguise.speedMps,
                    walk.disguise.endMode, walk.name, walk.configId
                )
            } else {
                startMarksWalk(walk.points, walk.disguise, walk.name, walk.configId)
            }
            onPendingWalkConsumed()
        }
    }

    // The favorite (if any) for the point the pin is on now.
    val currentFavorite = favorites.firstOrNull { samePlace(it.point, point) }

    Scaffold(
        topBar = {
            Column {
                CenterAlignedTopAppBar(
                    title = { Text(stringResource(R.string.app_name)) },
                    // An explicit solid surface: the default
                    // bar reads as see-through over the map.
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    // Permission audit (v1.0.11 F4): the
                    // shield at the top left opens the audit
                    // page, next to the search and settings
                    // buttons on the right.
                    navigationIcon = {
                        PressIconButton(onClick = onOpenAudit) {
                            Icon(Icons.Filled.Shield, contentDescription = stringResource(R.string.audit_title))
                        }
                    },
                    actions = {
                        PressIconButton(onClick = {
                            // Closing mid-search must cancel the
                            // in-flight job too (v1.0.72 F1):
                            // otherwise it writes its results /
                            // failure back into a closed search,
                            // and reopening shows a stale line
                            // for a search that never ran.
                            if (searchActive) {
                                searchJob?.cancel()
                                searching = false
                            }
                            searchActive = !searchActive
                        }) {
                            Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.search))
                        }
                        PressIconButton(onClick = onOpenSettings) {
                            Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings))
                        }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    Configuration.getInstance().load(
                        ctx,
                        ctx.getSharedPreferences("osmdroid", Context.MODE_PRIVATE)
                    )
                    Configuration.getInstance().userAgentValue = "TXSpot/${BuildConfig.VERSION_NAME}"
                    Configuration.getInstance().osmdroidBasePath =
                        File(ctx.filesDir, "osmdroid")
                    // Cache cap and trim line (v1.0.47 F4):
                    // the trim line defaults to 500 MB — see
                    // offlineCacheManager for why both are set.
                    Configuration.getInstance().tileFileSystemCacheMaxBytes =
                        16L * 1024 * 1024 * 1024
                    Configuration.getInstance().tileFileSystemCacheTrimBytes =
                        15L * 1024 * 1024 * 1024
                    val mapView = MapView(ctx).apply {
                        setTileSource(tileSourceFor(tileLayer))
                        setMultiTouchControls(true)
                        setBuiltInZoomControls(false)
                        controller.setZoom(prefs.lastZoom)
                        controller.setCenter(
                            GeoPoint(point.latitude, point.longitude)
                        )
                    }
                    // Remember the zoom the user is looking at
                    // (v1.0.45 F1): the factory above restores
                    // prefs.lastZoom, but nothing ever wrote it —
                    // every restart fell back to 12. Pinch, the
                    // +/− buttons and the follow lock's zoom all
                    // fire a zoom event, so one listener catches
                    // every way the zoom changes. (The initial
                    // setZoom runs before this listener is
                    // registered, so it does not write itself.)
                    mapView.addMapListener(object : MapListener {
                        override fun onScroll(event: ScrollEvent): Boolean {
                            // A manual drag breaks the follow lock
                            // (v1.1.14 F1): until now the lock
                            // stayed lit while the map no longer
                            // followed the pin in single-point
                            // mode — the 1-second tick only
                            // re-centers during a walk, and this
                            // listener did nothing at all. A
                            // scroll inside the animation window
                            // after one of our own animateTo
                            // calls is ignored, and a walk keeps
                            // its snap-back: the tick re-centers
                            // every second, so the guard never
                            // opens while walking.
                            if (followLocked &&
                                !MockService.isMarksWalking &&
                                !MockService.isRouteWalking &&
                                System.currentTimeMillis() -
                                    lastProgrammaticAnimateAt > 2_000
                            ) {
                                followLocked = false
                            }
                            return false
                        }
                        override fun onZoom(event: ZoomEvent): Boolean {
                            prefs.lastZoom = event.zoomLevel
                            return false
                        }
                    })
                    val events = MapEventsOverlay(object : MapEventsReceiver {
                        override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                            if (offlinePickMode) {
                                // Drawing a region: a tap adds a
                                // point instead of moving the pin.
                                offlinePoints = offlinePoints +
                                    LocationPoint(p.latitude, p.longitude)
                                return true
                            }
                            return false
                        }
                        override fun longPressHelper(p: GeoPoint): Boolean {
                            if (offlinePickMode) {
                                // While drawing, a long-press must
                                // not move the pin either.
                                return true
                            }
                            if ((routeEditMode || marksEditMode) &&
                                (MockService.isRouteWalking || MockService.isMarksWalking)
                            ) {
                                // Adding while a walk is running is
                                // locked: stop the walk first.
                                Toast.makeText(
                                    ctx,
                                    ctx.getString(R.string.walk_add_locked),
                                    Toast.LENGTH_SHORT
                                ).show()
                                return true
                            }
                            if (routeEditMode) {
                                // Editing a route: a long-press
                                // adds a stop instead of moving
                                // the pin.
                                val updated = addRouteStop(
                                    draftStops,
                                    LocationPoint(p.latitude, p.longitude)
                                )
                                if (updated == null) {
                                    Toast.makeText(
                                        ctx,
                                        ctx.getString(R.string.route_full),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    draftStops = updated
                                    prefs.saveDraftRoute(updated)
                                    hapticLongPress(ctx)
                                }
                            } else if (marksEditMode) {
                                // Marking points: a long-press
                                // adds a mark instead of moving
                                // the pin.
                                val updated = addMark(
                                    draftMarks,
                                    LocationPoint(p.latitude, p.longitude)
                                )
                                if (updated == null) {
                                    Toast.makeText(
                                        ctx,
                                        ctx.getString(R.string.marks_full),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    draftMarks = updated
                                    prefs.saveDraftMarks(updated)
                                    hapticLongPress(ctx)
                                }
                            } else {
                                moveMarkerTo(LocationPoint(p.latitude, p.longitude), false)
                                hapticLongPress(ctx)
                            }
                            return true
                        }
                    })
                    mapView.overlays.add(events)
                    val marker = Marker(mapView).apply {
                        position = GeoPoint(point.latitude, point.longitude)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    }
                    mapView.overlays.add(marker)
                    markerRef = marker
                    mapViewRef = mapView
                    mapView
                },
                update = { mapView ->
                    val wanted = tileSourceFor(tileLayer)
                    if (mapView.tileProvider.tileSource.name() != wanted.name()) {
                        mapView.setTileSource(wanted)
                    }
                    // Route overlays: rebuilt only when the
                    // route, the walked distance, or the mode
                    // changed, so typing in search does not
                    // redraw them for nothing. Which stops to
                    // draw is selectShownStops (v1.1.44 F1): a
                    // walk shows its own stops, an edit mode
                    // shows the draft being edited, an idle map
                    // shows nothing — a stale draft used to stay
                    // drawn forever as numbered bubbles that
                    // looked like a live walk. In jump mode the
                    // "walked" distance is the leg sum up to the
                    // current mark, so the next mark gets the
                    // white ring. On the way back (ping-pong)
                    // the walked part is the return leg, from
                    // the current position to the end.
                    val shownStops = selectShownStops(
                        marksWalking, routeWalking, routeEditMode, marksEditMode,
                        marksWalkStops, routeWalkStops, draftStops, draftMarks
                    )
                    val marksReversedNow = marksWalking && MockService.marksReversed
                    val routeReversedNow = routeWalking && MockService.routeReversed
                    val covered = if (marksWalking) {
                        if (MockService.marksMoveMode == MOVE_JUMP) {
                            cumulativeDistanceToIndex(marksWalkStops, marksWalkIndex).toDouble()
                        } else {
                            marksWalked
                        }
                    } else if (routeWalking) {
                        routeWalked
                    } else {
                        -1.0
                    }
                    val walkTotal = if (marksWalking) {
                        MockService.marksTotal
                    } else if (routeWalking) {
                        routeTotal
                    } else {
                        0.0
                    }
                    // The walked segment: forward it runs from
                    // the start, on the way back from the
                    // current position to the end.
                    val walkedFrom = if (covered < 0) 0.0
                        else if (marksReversedNow || routeReversedNow) covered else 0.0
                    val walkedTo = if (covered < 0) -1.0
                        else if (marksReversedNow || routeReversedNow) walkTotal else covered
                    val walking = marksWalking || routeWalking
                    // Corner arcs: the drawn line follows the
                    // rounded path while a marks walk is on.
                    val linePoints = if (marksWalking && MockService.marksCornerArc) {
                        smoothedMarksPath(marksWalkStops)
                    } else {
                        null
                    }
                    // The mark being fed right now turns green,
                    // and in smooth mode the leg being walked
                    // turns green with it. Jump mode has no leg,
                    // only the mark.
                    val greenIndex = if (marksWalking) marksWalkIndex else -1
                    val greenLegEnd = if (marksWalking && MockService.marksMoveMode == MOVE_SMOOTH) {
                        if (marksReversedNow) marksWalkIndex + 1 else marksWalkIndex
                    } else {
                        -1
                    }
                    // The green leg on a rounded walk is measured
                    // on the smoothed path, so it hugs the arc
                    // instead of running ahead of it.
                    val greenLegDistances =
                        if (marksWalking && MockService.marksCornerArc) {
                            smoothedMarkDistances(marksWalkStops)
                        } else {
                            null
                        }
                    val key = buildString {
                        append(shownStops.joinToString(";") {
                            String.format(
                                java.util.Locale.US, "%.6f,%.6f",
                                it.latitude, it.longitude
                            )
                        })
                        append("#").append(walkedTo.toInt())
                        append("#").append(walkedFrom.toInt())
                        append("#").append(walking)
                        append("#").append(greenIndex)
                        append("#").append(greenLegEnd)
                        append("#").append(linePoints != null)
                    }
                    if (key != routeOverlayState.key) {
                        routeOverlayState.key = key
                        mapView.overlays.removeAll(routeOverlayState.overlays)
                        routeOverlayState.overlays = buildRouteOverlays(
                            mapView, context, shownStops, walkedTo.toInt(),
                            walking, routeLineColor, routeWalkedColor,
                            routeWalkedColor, routeBubbleTextColor,
                            linePoints = linePoints,
                            walkedFromMeters = walkedFrom,
                            greenIndex = greenIndex,
                            greenLegEnd = greenLegEnd,
                            greenColor = greenColor,
                            greenLegDistances = greenLegDistances,
                            reversed = marksReversedNow || routeReversedNow
                        )
                        mapView.overlays.addAll(routeOverlayState.overlays)
                        mapView.invalidate()
                    }
                    // Offline region polygon: rebuilt only when
                    // the points or the mode changed.
                    val pickKey = offlinePoints.joinToString(";") {
                        String.format(
                            java.util.Locale.US, "%.6f,%.6f",
                            it.latitude, it.longitude
                        )
                    } + "#" + offlinePickMode
                    if (pickKey != offlineOverlayState.key) {
                        offlineOverlayState.key = pickKey
                        offlineOverlayState.polygon?.let { old ->
                            mapView.overlays.remove(old)
                            offlineOverlayState.polygon = null
                        }
                        if (offlinePoints.isNotEmpty()) {
                            // Three or more points: preview the
                            // closed loop (the confirm closes it
                            // for real with a straight line).
                            val drawn = offlinePoints.map {
                                GeoPoint(it.latitude, it.longitude)
                            }.let { pts ->
                                if (pts.size >= 3) pts + pts.first() else pts
                            }
                            val polygon = Polygon(mapView).apply {
                                points = drawn
                                fillColor = offlineFillColor
                                strokeColor = routeWalkedColor
                                strokeWidth = 3f
                            }
                            offlineOverlayState.polygon = polygon
                            mapView.overlays.add(polygon)
                        }
                        mapView.invalidate()
                    }
                },
                onRelease = { it.onDetach() }
            )

            // Search field + results, shown when the search icon is tapped.
            if (searchActive) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { value ->
                            searchQuery = value
                            searchJob?.cancel()
                            if (value.isBlank()) {
                                searchResults = emptyList()
                                // The cancelled job never reaches
                                // its `searching = false`: without
                                // this the "searching…" line stays
                                // up forever after clearing the box.
                                searching = false
                                searchFailed = false
                            } else {
                                runSearch(value)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.search_hint)) },
                        singleLine = true,
                        // A solid fill: the field floats over the
                        // map, and the tiles used to show through it.
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            disabledContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        trailingIcon = {
                            IconButton(onClick = {
                                // Cancel the in-flight search
                                // too (v1.0.72 F1): without this
                                // a late failure lands in the
                                // closed box and shows up on
                                // reopen under an empty query.
                                searchJob?.cancel()
                                searching = false
                                searchActive = false
                                searchQuery = ""
                                searchResults = emptyList()
                                searchFailed = false
                            }) {
                                Icon(Icons.Filled.Close, contentDescription = null)
                            }
                        }
                    )
                    if (searching) {
                        Text(
                            text = stringResource(R.string.searching),
                            modifier = Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (searchResults.isNotEmpty()) {
                        Card(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .heightIn(max = 320.dp)
                        ) {
                            LazyColumn {
                                items(searchResults) { result ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = {
                                                // Cancel the in-flight
                                                // search too (v1.0.94
                                                // F1): the same hole
                                                // v1.0.72 F1 closed for
                                                // the X button and the
                                                // magnifier — tapping a
                                                // result while a newer
                                                // search is still running
                                                // used to let it write
                                                // its results / failure
                                                // back into the closed
                                                // box, and reopening
                                                // showed them under an
                                                // empty query.
                                                searchJob?.cancel()
                                                searching = false
                                                searchFailed = false
                                                moveMarkerTo(result.point, true)
                                                searchActive = false
                                                searchQuery = ""
                                                searchResults = emptyList()
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalAlignment = Alignment.Start
                                            ) {
                                                Text(result.name)
                                            Text(
                                                result.detail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    }
                                }
                            }
                        }
                    } else if (searchFailed) {
                        Text(
                            text = stringResource(R.string.search_failed),
                            modifier = Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else if (searchQuery.isNotBlank() && !searching) {
                        Text(
                            text = stringResource(R.string.search_no_result),
                            modifier = Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // Route edit banner + mock-app-not-selected guide,
            // stacked under the top bar.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (routeEditMode && !searchActive) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.route_editing),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = stringResource(R.string.route_stops_count, draftStops.size) +
                                    " · " + stringResource(R.string.route_edit_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            Row(modifier = Modifier.padding(top = 12.dp)) {
                                OutlinedButton(onClick = { onRouteEditModeChange(false) }) {
                                    Text(stringResource(R.string.route_done_editing))
                                }
                                Spacer(Modifier.width(8.dp))
                                Button(onClick = { onOpenDynamic(KIND_ROUTE) }) {
                                    Text(stringResource(R.string.go_to_dynamic_route))
                                }
                            }
                        }
                    }
                }
                if (marksEditMode && !searchActive) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.marks_editing),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = stringResource(R.string.marks_count, draftMarks.size) +
                                    " · " + stringResource(R.string.marks_edit_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            Row(
                                modifier = Modifier.padding(top = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PressOutlinedButton(onClick = { onMarksEditModeChange(false) }) {
                                    Text(stringResource(R.string.route_done_editing))
                                }
                                PressButton(
                                    onClick = {
                                        // Starting a marks walk
                                        // while any feed runs kills
                                        // it silently; the favorites
                                        // route tab asks first, so
                                        // this button asks too
                                        // (v1.0.6 F3).
                                        if (MockService.isRunning) {
                                            showMarksInterruptConfirm = true
                                        } else {
                                            startMarksWalk(
                                                draftMarks,
                                                prefs.disguiseSettings(),
                                                draftMarksWalkName()
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    enabled = draftMarks.isNotEmpty()
                                ) {
                                    Text(stringResource(R.string.marks_start))
                                }
                            }
                            // The two clear buttons live on their
                            // own small row (v1.0.51): small text
                            // buttons, not big full-width ones —
                            // the ball-card buttons were already
                            // called too big once. Greyed out
                            // with nothing marked.
                            Row(
                                modifier = Modifier.padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TextButton(
                                    onClick = {
                                        // No confirm dialog for
                                        // one mark, and no silent
                                        // stop either: while a walk
                                        // runs this only says to
                                        // stop the walk first, like
                                        // the marks page row lock.
                                        if (MockService.isRouteWalking || MockService.isMarksWalking) {
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.walk_add_locked),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        } else {
                                            removeLastDraftMark(context)?.let { updated ->
                                                draftMarks = updated
                                                Toast.makeText(
                                                    context,
                                                    context.getString(R.string.marks_cleared_last),
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    },
                                    enabled = draftMarks.isNotEmpty()
                                ) {
                                    Text(stringResource(R.string.marks_clear_last))
                                }
                                TextButton(
                                    onClick = { showClearMarksConfirm = true },
                                    enabled = draftMarks.isNotEmpty()
                                ) {
                                    Text(stringResource(R.string.marks_clear))
                                }
                            }
                        }
                    }
                }
                if (offlinePickMode && !searchActive) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.offline_pick_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = stringResource(R.string.offline_pick_hint) +
                                    " · " + stringResource(
                                        R.string.offline_pick_count, offlinePoints.size
                                    ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            Row(
                                modifier = Modifier.padding(top = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PressOutlinedButton(
                                    onClick = {
                                        offlinePoints = offlinePoints.dropLast(1)
                                    },
                                    enabled = offlinePoints.isNotEmpty()
                                ) {
                                    Text(stringResource(R.string.offline_pick_undo))
                                }
                                PressOutlinedButton(
                                    onClick = { offlinePoints = emptyList() },
                                    enabled = offlinePoints.isNotEmpty()
                                ) {
                                    Text(stringResource(R.string.offline_pick_clear))
                                }
                                PressOutlinedButton(
                                    onClick = {
                                        offlinePoints = emptyList()
                                        onOfflinePickDone(null)
                                    }
                                ) {
                                    Text(stringResource(R.string.cancel))
                                }
                                PressButton(
                                    onClick = {
                                        // Confirm closes an open
                                        // loop with a straight line
                                        // (closeOfflinePolygon), so
                                        // the region is always a
                                        // closed shape.
                                        val closed = closeOfflinePolygon(offlinePoints)
                                        offlinePoints = emptyList()
                                        onOfflinePickDone(closed)
                                    },
                                    modifier = Modifier.weight(1f),
                                    enabled = offlinePoints.size >= 3
                                ) {
                                    Text(stringResource(R.string.offline_pick_confirm))
                                }
                            }
                        }
                    }
                }
                if (!mockSelected && !searchActive) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.mock_guide_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = stringResource(R.string.mock_guide_body),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                            Button(
                                onClick = { openDevSettings(context) },
                                modifier = Modifier.padding(top = 12.dp)
                            ) {
                                Text(stringResource(R.string.go_to_settings))
                            }
                        }
                    }
                }
                // Resume-failed guide card (v1.0.6): the user
                // tapped "restart last setup" and a gate was
                // closed. Say which gate, and give the fix —
                // not just a toast that leaves them to find
                // the way themselves.
                if (resumeGateFailure != null && !searchActive) {
                    val gates = resumeGateFailure!!
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.feed_resume_gate_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = stringResource(
                                    when {
                                        gates.mockMissing && gates.locationMissing ->
                                            R.string.feed_resume_gate_both_body
                                        gates.mockMissing ->
                                            R.string.feed_resume_gate_mock_body
                                        else ->
                                            R.string.feed_resume_gate_location_body
                                    }
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                            Row(
                                modifier = Modifier.padding(top = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (gates.mockMissing) {
                                    Button(onClick = { openDevSettings(context) }) {
                                        Text(stringResource(R.string.feed_resume_gate_mock_button))
                                    }
                                }
                                if (gates.locationMissing) {
                                    Button(onClick = {
                                        pendingResumeRetry = true
                                        permissionLauncher.launch(locationPermissions())
                                    }) {
                                        Text(stringResource(R.string.feed_resume_gate_location_button))
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.padding(top = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(onClick = { retryResume() }) {
                                    Text(stringResource(R.string.feed_resume_gate_retry))
                                }
                                TextButton(onClick = { resumeGateFailure = null }) {
                                    Text(stringResource(R.string.feed_resume_gate_dismiss))
                                }
                            }
                        }
                    }
                }
            }

            // Layer switch, top-right of the map. Hidden while
            // the search field or a top banner is showing —
            // they share that corner and it used to sit on top
            // of the search close button and the banner card.
            if (!searchActive && !routeEditMode && !marksEditMode && !offlinePickMode &&
                mockSelected && resumeGateFailure == null
            ) {
                FilledIconButton(
                    onClick = {
                        tileLayer = if (tileLayer == Prefs.LAYER_OSM) {
                            Prefs.LAYER_ESRI
                        } else {
                            Prefs.LAYER_OSM
                        }
                        prefs.tileLayer = tileLayer
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    Icon(Icons.Filled.Layers, contentDescription = stringResource(R.string.map_layer))
                }
            }

            // Bottom stack, one column pinned to the bottom:
            // zoom buttons, then the bottom sheet. Nothing is
            // positioned with a fixed offset any more, so a
            // taller sheet can never cover the buttons above it.
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                // Ball-failure banner (v1.0.13 F5): the ball
                // failed while a feed is running, and the
                // reason used to live only in Settings — the
                // user staring at the map (follow on) saw
                // nothing and had no way to fix it. Show the
                // reason here, with a button straight to the
                // switch that fixes it.
                AnimatedVisibility(
                    visible = shouldShowBallBanner(
                        mocking, ballEnabled, ballError, ballErrorAt,
                        ballBannerDismissedKey
                    ),
                    enter = fadeIn(animationSpec = tween(200)) +
                        slideInVertically(animationSpec = tween(200)) { it / 2 },
                    exit = fadeOut(animationSpec = tween(200)) +
                        slideOutVertically(animationSpec = tween(200)) { it / 2 },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                ) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.float_ball_banner_title),
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = ballError,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                // The fix depends on why it
                                // failed: no overlay permission
                                // goes to the overlay page; a
                                // Meizu refusal goes to the
                                // background pop-up page;
                                // anything else has no page to
                                // open, only dismiss.
                                if (!ballOverlayGranted) {
                                    Button(onClick = {
                                        prefs.recordPermissionRequest(
                                            AUDIT_PERMISSION_OVERLAY, null
                                        )
                                        try {
                                            context.startActivity(
                                                overlayPermissionIntent(context)
                                            )
                                        } catch (_: Exception) {
                                            // A button that does
                                            // nothing and says
                                            // nothing looks broken
                                            // (v1.0.15 F2).
                                            toast(R.string.open_settings_failed)
                                        }
                                    }) {
                                        Text(stringResource(R.string.float_ball_open_permission))
                                    }
                                } else if (shouldShowBallVendorHint(
                                        ballError,
                                        Build.MANUFACTURER,
                                        Build.DISPLAY
                                    )
                                ) {
                                    Button(onClick = {
                                        if (!openMeizuBackgroundPopupSettings(context)) {
                                            toast(R.string.open_settings_failed)
                                        }
                                    }) {
                                        Text(stringResource(R.string.float_ball_open_popup))
                                    }
                                }
                                TextButton(onClick = {
                                    ballBannerDismissedKey =
                                        ballBannerKey(ballError, ballErrorAt)
                                }) {
                                    Text(stringResource(R.string.float_ball_banner_dismiss))
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 16.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Follow lock: tap once to lock the
                        // screen center onto the pin, tap again
                        // to unlock. A single point glides to
                        // the pin and zooms in; a walk only
                        // centers, keeping the zoom. Grey until
                        // a feed is running. Marks mode now
                        // opens only from the marks page.
                        FilledIconButton(
                            onClick = {
                                if (!mocking) {
                                    toast(R.string.follow_need_mocking)
                                } else if (followLocked) {
                                    followLocked = false
                                    hapticClick(context)
                                } else {
                                    followLocked = true
                                    hapticClick(context)
                                    if (!marksWalking && !routeWalking) {
                                        animateMapTo(point, 17.0)
                                    } else {
                                        animateMapTo(point)
                                    }
                                }
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (followLocked) {
                                    MaterialTheme.colorScheme.primary
                                } else if (!mocking) {
                                    MaterialTheme.colorScheme.surfaceContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                }
                            )
                        ) {
                            Icon(
                                Icons.Filled.PushPin,
                                contentDescription = stringResource(
                                    if (followLocked) R.string.follow_locked
                                    else R.string.follow_unlocked
                                ),
                                tint = if (followLocked) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else if (!mocking) {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        FilledIconButton(onClick = {
                            mapViewRef?.controller?.zoomIn()
                            hapticClick(context)
                        }) {
                            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.zoom_in))
                        }
                        FilledIconButton(onClick = {
                            mapViewRef?.controller?.zoomOut()
                            hapticClick(context)
                        }) {
                            Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.zoom_out))
                        }
                    }
                }

                // Bottom sheet: collapsed it is one peek row —
                // status + Start/Stop + a chevron. Tap the row
                // to expand the full card: coordinates, status
                // and the shortcut grid. The height eases with
                // one 250ms tween (v1.0.8 F10: the old bouncy
                // spring overshot and re-laid the card out
                // several frames backwards, which read as a
                // stutter), and the expanded part only fades.
                // The status line and the expanded content are
                // leaf composables, so the once-a-second tick
                // recomposes two small texts, not the card.
                // The shortcut buttons are icon-over-label
                // now, two lines, no ellipsis — the old
                // one-line row cut every label to "…".
                val statusTextBase = if (marksWalking) {
                    stringResource(R.string.marks_walking, marksWalkName ?: "") +
                        " · " + stringResource(
                            R.string.marks_status_short,
                            marksWalkIndex + 1,
                            marksWalkStops.size
                        )
                } else if (routeWalking) {
                    val remaining = remainingMeters(routeWalkStops, routeWalked)
                    val station = if (routeWalkReversed) {
                        stationIndexWhenReversing(routeWalkStops, routeWalked)
                    } else {
                        stationIndexAtDistance(routeWalkStops, routeWalked)
                    }
                    stringResource(R.string.route_walking, routeWalkName ?: "") +
                        " · " + stringResource(
                            R.string.route_status_short,
                            station,
                            routeWalkStops.size,
                            formatDistance(remaining),
                            routeMinutes(remaining, MockService.routeSpeedMps)
                        )
                } else if (mocking) {
                    val base = stringResource(R.string.status_mocking, mockingMinutes)
                    val remaining = autoStopRemaining
                    if (remaining != null) {
                        "$base · ${stringResource(R.string.status_auto_stop, remaining)}"
                    } else {
                        base
                    }
                } else {
                    stringResource(R.string.status_not_started)
                }
                // Paused (v1.0.59 F2): the ball and the
                // notification both say so — the home
                // status line used to keep counting like
                // nothing happened. The minutes stay
                // wall-clock, like the notification; only
                // the prefix is added.
                val statusText = if (paused) {
                    stringResource(R.string.float_ball_paused) + " · " + statusTextBase
                } else {
                    statusTextBase
                }
                val startLabel = if (marksEditMode && draftMarks.isNotEmpty()) {
                    stringResource(R.string.marks_start_with_count, draftMarks.size)
                } else {
                    stringResource(R.string.start_mock)
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                        .animateContentSize(animationSpec = tween(250, easing = FastOutSlowInEasing))
                ) {
                    Column(
                        modifier = Modifier.padding(
                            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp
                        )
                    ) {
                        // Peek row: handle, status, Start/Stop, chevron.
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(32.dp)
                                    .height(4.dp)
                                    .background(
                                        MaterialTheme.colorScheme.outlineVariant,
                                        RoundedCornerShape(2.dp)
                                    )
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pressable { bottomExpanded = !bottomExpanded },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BottomStatusText(
                                statusText = statusText,
                                modifier = Modifier.weight(1f)
                            )
                            if (mocking) {
                                PressButton(onClick = ::stopMocking) {
                                    Text(stringResource(R.string.stop))
                                }
                            } else {
                                PressButton(
                                    onClick = {
                                        if (marksEditMode && draftMarks.isNotEmpty()) {
                                            // Same rule as the marks
                                            // banner button (v1.0.6
                                            // F3): starting while any
                                            // feed runs asks first,
                                            // so a walk is never
                                            // killed silently.
                                            if (MockService.isRunning) {
                                                showMarksInterruptConfirm = true
                                            } else {
                                                startMarksWalk(
                                                    draftMarks,
                                                    prefs.disguiseSettings(),
                                                    draftMarksWalkName()
                                                )
                                            }
                                        } else {
                                            startMocking()
                                        }
                                    },
                                    enabled = mockSelected
                                ) {
                                    Text(startLabel)
                                }
                            }
                            PressIconButton(onClick = { bottomExpanded = !bottomExpanded }) {
                                Icon(
                                    if (bottomExpanded) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                                    contentDescription = stringResource(
                                        if (bottomExpanded) R.string.collapse else R.string.expand
                                    )
                                )
                            }
                        }
                        AnimatedVisibility(
                            visible = bottomExpanded,
                            enter = fadeIn(tween(200)),
                            exit = fadeOut(tween(200))
                        ) {
                            HomeBottomExpanded(
                                point = point,
                                marksWalking = marksWalking,
                                routeWalking = routeWalking,
                                currentFavorite = currentFavorite,
                                mocking = mocking,
                                lastConnected = lastConnected,
                                draftMarksCount = draftMarks.size,
                                draftRouteCount = draftStops.size,
                                onRestartLastConnected = { restartLastConnected() },
                                onCoordinateDialog = { showCoordinateDialog = true },
                                onToggleFavorite = { toggleFavoriteCurrent() },
                                onOpenFavorites = onOpenFavorites,
                                onOpenHistory = onOpenHistory,
                                onOpenTimers = onOpenTimers,
                                onOpenDynamic = onOpenDynamic,
                                dynamicMode = dynamicMode,
                                onAutoStop = { showAutoStopDialog = true }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCoordinateDialog) {
        CoordinateDialog(
            initial = point,
            onDismiss = { showCoordinateDialog = false },
            onConfirm = { newPoint ->
                showCoordinateDialog = false
                moveMarkerTo(newPoint, true)
            }
        )
    }

    if (showNameDialog) {
        NamePlaceDialog(
            titleRes = R.string.name_place_title,
            initialName = formatPoint(point),
            onDismiss = { showNameDialog = false },
            onConfirm = { name ->
                val now = System.currentTimeMillis()
                val updated = addFavorite(
                    favorites,
                    newSavedPlace(name, point, now)
                )
                if (updated == null) {
                    toast(R.string.favorites_full)
                } else {
                    favorites = updated
                    prefs.saveFavorites(favorites)
                    toast(R.string.favorite_saved)
                }
                showNameDialog = false
            }
        )
    }

    if (showWalkNameDialog) {
        NamePlaceDialog(
            titleRes = R.string.fav_walk_name_title,
            initialName = routeWalkName ?: marksWalkName
                ?: formatPoint(
                    routeWalkStops.firstOrNull()
                        ?: marksWalkStops.firstOrNull()
                        ?: point
                ),
            onDismiss = { showWalkNameDialog = false },
            onConfirm = { name ->
                showWalkNameDialog = false
                saveCurrentWalkConfig(name)
            }
        )
    }

    if (showAutoStopDialog) {
        AutoStopDialog(
            initialMinutes = autoStopRemaining,
            onDismiss = { showAutoStopDialog = false },
            onConfirm = { minutes ->
                showAutoStopDialog = false
                if (minutes == null) {
                    prefs.autoStopAtMillis = 0L
                    prefs.autoStopFromDefault = false
                    autoStopRemaining = null
                    toast(R.string.auto_stop_off)
                } else {
                    prefs.autoStopAtMillis =
                        System.currentTimeMillis() + minutes * 60_000L
                    // Hand-set (v1.1.2 F1): a deadline the
                    // user typed here survives the next
                    // feed change, unlike one the default
                    // applied at a start.
                    prefs.autoStopFromDefault = false
                    autoStopRemaining = minutes
                    Toast.makeText(
                        context,
                        context.getString(R.string.auto_stop_set, minutes),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    if (showBatteryGuide) {
        AlertDialog(
            onDismissRequest = { showBatteryGuide = false },
            title = { Text(stringResource(R.string.background_guide_title)) },
            text = { Text(stringResource(R.string.background_guide_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showBatteryGuide = false
                    try {
                        context.startActivity(batteryWhitelistIntent(context))
                    } catch (_: Exception) {
                        // A button that does nothing and says
                        // nothing looks broken (v1.0.15 F2).
                        toast(R.string.open_settings_failed)
                    }
                }) {
                    Text(stringResource(R.string.background_guide_open))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatteryGuide = false }) {
                    Text(stringResource(R.string.background_guide_later))
                }
            }
        )
    }

    // GPS-may-pause confirm for the marks banner Start
    // (v1.0.6 F3): same wording as the favorites route tab.
    if (showMarksInterruptConfirm) {
        AlertDialog(
            onDismissRequest = { showMarksInterruptConfirm = false },
            title = { Text(stringResource(R.string.fav_interrupt_title)) },
            text = { Text(stringResource(R.string.fav_interrupt_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showMarksInterruptConfirm = false
                    startMarksWalk(
                        draftMarks,
                        prefs.disguiseSettings(),
                        draftMarksWalkName()
                    )
                }) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showMarksInterruptConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Clear-marks confirm (v1.0.51): same shared clear
    // as the marks page — stop a running marks walk
    // first, wipe the persisted draft, pins vanish at
    // once because the overlay key holds the stops list.
    if (showClearMarksConfirm) {
        AlertDialog(
            onDismissRequest = { showClearMarksConfirm = false },
            title = { Text(stringResource(R.string.marks_clear)) },
            text = {
                Text(
                    stringResource(
                        if (marksWalking) R.string.marks_clear_confirm_stop
                        else R.string.marks_clear_confirm_count,
                        draftMarks.size
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val count = clearDraftMarks(context)
                    draftMarks = emptyList()
                    showClearMarksConfirm = false
                    Toast.makeText(
                        context,
                        context.getString(R.string.marks_cleared_count, count),
                        Toast.LENGTH_SHORT
                    ).show()
                }) {
                    Text(stringResource(R.string.marks_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearMarksConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

/**
 * One cell of the bottom-sheet shortcut grid: icon over a
 * two-line label, so the text is never cut to "…". Kept
 * compact on purpose (v1.1.37): a 20dp icon, 2dp gaps and
 * 4dp vertical content padding bring the cell to about
 * 50dp tall, still above the 40dp minimum touch height.
 */
@Composable
private fun ShortcutButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    PressOutlinedButton(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 2.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
fun CoordinateDialog(
    initial: LocationPoint,
    onDismiss: () -> Unit,
    onConfirm: (LocationPoint) -> Unit
) {
    var latText by rememberSaveable { mutableStateOf(String.format(java.util.Locale.US, "%.6f", initial.latitude)) }
    var lonText by rememberSaveable { mutableStateOf(String.format(java.util.Locale.US, "%.6f", initial.longitude)) }
    var error by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.input_coordinates)) },
        text = {
            Column {
                OutlinedTextField(
                    value = latText,
                    onValueChange = {
                        latText = it
                        error = false
                    },
                    label = { Text(stringResource(R.string.latitude)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = lonText,
                    onValueChange = {
                        lonText = it
                        error = false
                    },
                    label = { Text(stringResource(R.string.longitude)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error) {
                    Text(
                        text = stringResource(R.string.invalid_coordinates),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val lat = latText.toDoubleOrNull()
                val lon = lonText.toDoubleOrNull()
                if (lat == null || lon == null || !isValidPoint(LocationPoint(lat, lon))) {
                    error = true
                } else {
                    onConfirm(LocationPoint(lat, lon))
                }
            }) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

/**
 * Per-session auto-stop: how long this feed should keep
 * running before it stops itself. Six capsule options in
 * two rows of three; "custom" opens a minutes field.
 * Returns null for "no auto-stop".
 */
@Composable
fun AutoStopDialog(
    initialMinutes: Int?,
    onDismiss: () -> Unit,
    onConfirm: (Int?) -> Unit
) {
    val minutesLabel = stringResource(R.string.auto_stop_minutes)
    val fixed = listOf(5, 10, 30, 60)
    val initialIndex = when (initialMinutes) {
        null -> 0
        5 -> 1
        10 -> 2
        30 -> 3
        60 -> 4
        else -> 5
    }
    var selected by rememberSaveable { mutableStateOf(initialIndex) }
    var customText by rememberSaveable {
        mutableStateOf(
            if (initialIndex == 5) (initialMinutes ?: 0).toString() else ""
        )
    }
    var error by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.auto_stop)) },
        text = {
            Column {
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.auto_stop_none) to (selected == 0),
                        "5 $minutesLabel" to (selected == 1),
                        "10 $minutesLabel" to (selected == 2)
                    ),
                    onSelect = { index ->
                        selected = index
                        error = false
                    }
                )
                Spacer(Modifier.height(8.dp))
                CapsuleRow(
                    options = listOf(
                        "30 $minutesLabel" to (selected == 3),
                        "60 $minutesLabel" to (selected == 4),
                        stringResource(R.string.auto_stop_custom) to (selected == 5)
                    ),
                    onSelect = { index ->
                        selected = index + 3
                        error = false
                    }
                )
                if (selected == 5) {
                    OutlinedTextField(
                        value = customText,
                        onValueChange = {
                            customText = it
                            error = false
                        },
                        label = { Text(stringResource(R.string.auto_stop_minutes)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                    )
                    if (error) {
                        Text(
                            text = stringResource(R.string.auto_stop_invalid),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val minutes = when (selected) {
                    0 -> null
                    1 -> 5
                    2 -> 10
                    3 -> 30
                    4 -> 60
                    else -> customText.toIntOrNull()?.takeIf { it in 1..720 }
                }
                if (selected == 5 && minutes == null) {
                    error = true
                } else {
                    onConfirm(minutes)
                }
            }) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

/** Plain holder for the drawn route overlays (see MapScreen). */
private class RouteOverlayState {
    var key = ""
    var overlays: List<Overlay> = emptyList()
}

/** Plain holder for the drawn offline-region polygon (see MapScreen). */
private class OfflineOverlayState {
    var key = ""
    var polygon: Polygon? = null
}

/**
 * The bottom sheet's peek-row status line, kept as a leaf
 * (v1.0.8 F10): the once-a-second tick recomposes this
 * one line, not the whole card.
 */
@Composable
private fun BottomStatusText(statusText: String, modifier: Modifier = Modifier) {
    Text(
        text = statusText,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * The bottom sheet's expanded content: coordinates and
 * the shortcut grid (v1.0.8 F10). A leaf so the tick
 * does not recompose the buttons with the status text.
 */
@Composable
private fun HomeBottomExpanded(
    point: LocationPoint,
    marksWalking: Boolean,
    routeWalking: Boolean,
    currentFavorite: SavedPlace?,
    mocking: Boolean,
    lastConnected: LastConnectedRecord?,
    draftMarksCount: Int,
    draftRouteCount: Int,
    onRestartLastConnected: () -> Unit,
    onCoordinateDialog: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenTimers: () -> Unit,
    onOpenDynamic: (String) -> Unit,
    dynamicMode: String,
    onAutoStop: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = stringResource(R.string.latitude),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = String.format(java.util.Locale.US, "%.6f", point.latitude),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = stringResource(R.string.longitude),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Text(
                    text = String.format(java.util.Locale.US, "%.6f", point.longitude),
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }
        // Last connected (v1.0.32 F1): the record the last
        // feed was connected to — one tap restarts it, no
        // digging through favorites. Only when idle; while
        // a feed runs the sheet shows the running feed.
        if (!mocking && lastConnected != null) {
            PressOutlinedButton(
                onClick = onRestartLastConnected,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            ) {
                Icon(Icons.Filled.History, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.last_connected),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = lastConnected.name
                            ?: formatPoint(lastConnected.displayPoint()),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.last_connected_restart))
            }
        }
        // Stale-draft reminder (v1.1.45 L4): a draft the user
        // forgot about — idle only, and only as a row in the
        // sheet, never drawn on the map (v1.1.44 F1). One row
        // per draft; the button opens the matching half of
        // the dynamic-route page, where the count and the
        // clear action already live.
        if (!mocking) {
            for (kind in visibleDraftHints(draftMarksCount, draftRouteCount)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (kind == KIND_ROUTE) Icons.Filled.Route else Icons.Filled.Place,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (kind == KIND_ROUTE) R.string.draft_hint_route
                            else R.string.draft_hint_marks,
                            if (kind == KIND_ROUTE) draftRouteCount else draftMarksCount
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { onOpenDynamic(kind) }) {
                        Text(stringResource(R.string.go_to_dynamic_route))
                    }
                }
            }
        }
        Row(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PressOutlinedButton(
                onClick = onCoordinateDialog,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                Icon(
                    Icons.Filled.LocationOn,
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(R.string.input_coordinates),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            PressOutlinedButton(
                onClick = onToggleFavorite,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                Icon(
                    if (marksWalking || routeWalking) Icons.Filled.Route
                    else if (currentFavorite != null) Icons.Filled.Star
                    else Icons.Filled.StarBorder,
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(
                        if (marksWalking || routeWalking) R.string.fav_save_walk
                        else if (currentFavorite != null) R.string.fav_saved_label
                        else R.string.fav_save_point
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            modifier = Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShortcutButton(
                icon = Icons.Filled.CollectionsBookmark,
                label = stringResource(R.string.favorites),
                onClick = onOpenFavorites,
                modifier = Modifier.weight(1f)
            )
            ShortcutButton(
                icon = Icons.Filled.History,
                label = stringResource(R.string.history),
                onClick = onOpenHistory,
                modifier = Modifier.weight(1f)
            )
            ShortcutButton(
                icon = Icons.Filled.Schedule,
                label = stringResource(R.string.timer),
                onClick = onOpenTimers,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShortcutButton(
                icon = Icons.Filled.Route,
                label = stringResource(R.string.dynamic_route),
                onClick = { onOpenDynamic(dynamicMode) },
                modifier = Modifier.weight(1f)
            )
            if (mocking) {
                ShortcutButton(
                    icon = Icons.Filled.Timer,
                    label = stringResource(R.string.auto_stop),
                    onClick = onAutoStop,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * The route drawn on the map: the whole route as a grey
 * line, the walked part in the theme colour on top, and
 * one numbered bubble per stop. The stop the walker is
 * heading for gets a white ring so it stands out.
 */
private fun buildRouteOverlays(
    mapView: MapView,
    context: Context,
    stops: List<LocationPoint>,
    walkedMeters: Int,
    walking: Boolean,
    lineColor: Int,
    walkedColor: Int,
    bubbleColor: Int,
    bubbleTextColor: Int,
    linePoints: List<LocationPoint>? = null,
    walkedFromMeters: Double = 0.0,
    greenIndex: Int = -1,
    greenLegEnd: Int = -1,
    greenColor: Int = 0,
    greenLegDistances: List<Double>? = null,
    reversed: Boolean = false
): List<Overlay> {
    if (stops.isEmpty()) return emptyList()
    val out = ArrayList<Overlay>()
    // The drawn line follows the rounded path when corner arcs
    // are on; the bubbles stay pinned to the real marks.
    val lineStops = linePoints ?: stops
    if (lineStops.size >= 2) {
        val full = Polyline().apply {
            setPoints(lineStops.map { GeoPoint(it.latitude, it.longitude) })
            outlinePaint.color = lineColor
            outlinePaint.strokeWidth = 8f
            outlinePaint.style = Paint.Style.STROKE
            outlinePaint.isAntiAlias = true
        }
        out.add(full)
        if (walking && walkedMeters >= 0) {
            val walkedPoints = subRoutePointsBetween(
                lineStops, walkedFromMeters, walkedMeters.toDouble()
            )
            if (walkedPoints.size >= 2) {
                val walked = Polyline().apply {
                    setPoints(walkedPoints.map { GeoPoint(it.latitude, it.longitude) })
                    outlinePaint.color = walkedColor
                    outlinePaint.strokeWidth = 8f
                    outlinePaint.style = Paint.Style.STROKE
                    outlinePaint.isAntiAlias = true
                }
                out.add(walked)
            }
        }
        // The leg being walked right now, in green: the leg
        // ending at the mark being fed (or, on the way back,
        // the leg starting at it).
        if (walking && greenLegEnd in 1 until stops.size && greenColor != 0) {
            // On a rounded walk the leg ends are measured on
            // the smoothed path (see smoothedMarkDistances);
            // on a straight walk they are the leg sums.
            val from = greenLegDistances?.getOrNull(greenLegEnd - 1)
                ?: cumulativeDistanceToIndex(stops, greenLegEnd - 1)
            val to = greenLegDistances?.getOrNull(greenLegEnd)
                ?: cumulativeDistanceToIndex(stops, greenLegEnd)
            val legPoints = subRoutePointsBetween(lineStops, from, to)
            if (legPoints.size >= 2) {
                val green = Polyline().apply {
                    setPoints(legPoints.map { GeoPoint(it.latitude, it.longitude) })
                    outlinePaint.color = greenColor
                    outlinePaint.strokeWidth = 8f
                    outlinePaint.style = Paint.Style.STROKE
                    outlinePaint.isAntiAlias = true
                }
                out.add(green)
            }
        }
    }
    // The ring follows the walker: while reversing, the
    // position is walkedFromMeters (walkedMeters is the end
    // of the drawn segment, i.e. the total — the old code
    // pinned the ring on the last stop for the whole return).
    val targetStation = if (walking) {
        if (reversed) stationIndexWhenReversing(stops, walkedFromMeters)
        else stationIndexAtDistance(stops, walkedMeters.toDouble())
    } else {
        -1
    }
    stops.forEachIndexed { index, stop ->
        val marker = Marker(mapView).apply {
            position = GeoPoint(stop.latitude, stop.longitude)
            icon = numberedStopIcon(
                context, index + 1, index + 1 == targetStation,
                if (index == greenIndex && greenColor != 0) greenColor else bubbleColor,
                bubbleTextColor
            )
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            // Swallow taps: the bubble is a label, not a button.
            setOnMarkerClickListener { _, _ -> true }
        }
        out.add(marker)
    }
    return out
}

/** A theme-coloured circle with a number, drawn in code — no asset needed. */
private fun numberedStopIcon(
    context: Context,
    number: Int,
    highlight: Boolean,
    bubbleColor: Int,
    textColor: Int
): Drawable {
    val size = 96
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val circle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = bubbleColor
        style = Paint.Style.FILL
    }
    canvas.drawCircle(size / 2f, size / 2f, 42f, circle)
    if (highlight) {
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawCircle(size / 2f, size / 2f, 42f, ring)
    }
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColor
        textSize = 44f
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    val y = size / 2f - (text.descent() + text.ascent()) / 2f
    canvas.drawText(number.toString(), size / 2f, y, text)
    return BitmapDrawable(context.resources, bitmap)
}
