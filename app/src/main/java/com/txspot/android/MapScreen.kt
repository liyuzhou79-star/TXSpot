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
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.PinDrop
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Overlay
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
/** A marks walk waiting on the location permission dialog. */
private data class PendingMarksWalk(
    val points: List<LocationPoint>,
    val disguise: DisguiseSettings,
    val name: String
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    onOpenSettings: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenTimers: () -> Unit,
    onOpenRoutes: () -> Unit,
    onOpenMarks: () -> Unit,
    routeEditMode: Boolean,
    onRouteEditModeChange: (Boolean) -> Unit,
    marksEditMode: Boolean,
    onMarksEditModeChange: (Boolean) -> Unit,
    pendingPoint: PendingPoint?,
    onPendingConsumed: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    val scope = rememberCoroutineScope()
    val routeLineColor = MaterialTheme.colorScheme.outline.toArgb()
    val routeWalkedColor = MaterialTheme.colorScheme.primary.toArgb()
    val routeBubbleTextColor = MaterialTheme.colorScheme.onPrimary.toArgb()
    val greenColor = androidx.compose.ui.graphics.Color(0xFF2E7D32).toArgb()

    var point by remember { mutableStateOf(prefs.lastPoint()) }
    var mocking by remember { mutableStateOf(MockService.isRunning) }
    var mockingSince by remember { mutableStateOf<Long?>(null) }
    var mockingMinutes by remember { mutableStateOf(0) }
    var mockSelected by remember { mutableStateOf(MockManager.isMockAppSelected(context)) }
    var searchQuery by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<SearchResult>>(emptyList()) }
    var searchActive by remember { mutableStateOf(false) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var showCoordinateDialog by remember { mutableStateOf(false) }
    var tileLayer by remember { mutableStateOf(prefs.tileLayer) }
    var favorites by remember { mutableStateOf(prefs.favorites()) }
    var frequentPlaces by remember { mutableStateOf(prefs.frequentPlaces()) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var showNameDialog by remember { mutableStateOf(false) }
    // The bottom sheet: collapsed it is one peek row.
    var bottomExpanded by remember { mutableStateOf(false) }
    // A Start tap that arrived before the permission came back.
    var pendingStart by remember { mutableStateOf<PendingPoint?>(null) }
    var pendingMarksWalk by remember { mutableStateOf<PendingMarksWalk?>(null) }
    var showAutoStopDialog by remember { mutableStateOf(false) }
    // First-start battery-whitelist guide, shown once.
    var showBatteryGuide by remember { mutableStateOf(false) }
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
    var marksWalking by remember { mutableStateOf(MockService.isMarksWalking) }
    var marksWalked by remember { mutableStateOf(MockService.marksCovered) }
    var marksWalkStops by remember { mutableStateOf(MockService.marksStopsSnapshot) }
    var marksWalkName by remember { mutableStateOf(MockService.marksName) }
    var marksWalkIndex by remember { mutableStateOf(MockService.marksIndex) }
    var marksWalkReversed by remember { mutableStateOf(MockService.marksReversed) }
    var routeWalkReversed by remember { mutableStateOf(MockService.routeReversed) }
    // Signature of the route overlays currently drawn, so a
    // search keystroke does not rebuild them for nothing.
    // Plain refs, not snapshot state: the AndroidView update
    // block writes them outside composition.
    val routeOverlayState = remember { RouteOverlayState() }

    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var markerRef by remember { mutableStateOf<Marker?>(null) }

    // System back while editing a route or marks leaves the
    // edit mode instead of closing the app; the banner has a
    // Done button too, but back is the handier way out.
    BackHandler(enabled = routeEditMode || marksEditMode) {
        if (routeEditMode) onRouteEditModeChange(false)
        else if (marksEditMode) onMarksEditModeChange(false)
    }

    // Refresh the "mock app selected" flag every time the screen
    // comes back — the user may have just picked it in Settings.
    LaunchedEffect(Unit) {
        mockSelected = MockManager.isMockAppSelected(context)
        mocking = MockService.isRunning
        favorites = prefs.favorites()
        frequentPlaces = prefs.frequentPlaces()
        draftStops = prefs.draftRoute()
        draftMarks = prefs.draftMarks()
        routeWalking = MockService.isRouteWalking
        marksWalking = MockService.isMarksWalking
        // The process may have been killed while a feed was
        // running: bring the persisted feed back so the home
        // screen never shows "not started" for a feed that is
        // supposed to be running. A feed the user stopped
        // leaves no record behind, so this never revives one.
        if (!MockService.isRunning) {
            resumeFeedIfNeeded(context)?.let { startedAt ->
                mocking = true
                mockingSince = startedAt
            }
        }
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
                val stopAt = prefs.autoStopAtMillis
                autoStopRemaining = if (stopAt > 0) {
                    remainingMinutes(stopAt, now).takeIf { it > 0 }
                } else {
                    null
                }
                if (MockService.isMarksWalking) {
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
                } else if (marksWalking) {
                    // The marks walk just ended (finished or
                    // stopped): keep the last fed point, then
                    // fall back to the idle state.
                    marksWalking = false
                    marksWalked = 0.0
                    marksWalkStops = emptyList()
                    marksWalkName = null
                    marksWalkIndex = 0
                    marksWalkReversed = false
                    prefs.saveLastPoint(point)
                    mocking = MockService.isRunning
                } else if (MockService.isRouteWalking) {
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
                } else if (routeWalking) {
                    // The walk just ended (finished or
                    // stopped): keep the last walked point as
                    // the current point, then fall back to
                    // the idle state.
                    routeWalking = false
                    routeWalked = 0.0
                    routeTotal = 0.0
                    routeWalkName = null
                    routeWalkStops = emptyList()
                    routeWalkReversed = false
                    prefs.saveLastPoint(point)
                    mocking = MockService.isRunning
                } else if (shouldClearStaleMocking(MockService.isRunning, start, now)) {
                    // The single-point feed ended on its own
                    // (auto-stop, watchdog, a timer stop) and
                    // the home screen was still showing it as
                    // running. Flipping mocking restarts this
                    // effect, whose else branch clears the
                    // counters.
                    mocking = false
                }
                delay(1_000)
            }
        } else {
            mockingSince = null
            mockingMinutes = 0
            autoStopRemaining = null
            routeWalking = false
            marksWalking = false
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
        point = newPoint
        prefs.saveLastPoint(newPoint)
        markerRef?.let { marker ->
            marker.position = GeoPoint(newPoint.latitude, newPoint.longitude)
            mapViewRef?.invalidate()
        }
        if (animate) {
            mapViewRef?.controller?.animateTo(
                GeoPoint(newPoint.latitude, newPoint.longitude)
            )
        }
        // If a feed is already running, the pin and the feed must
        // never disagree: re-point the service at the new point.
        if (mocking) {
            MockService.start(context, newPoint)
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

    fun toast(res: Int) {
        Toast.makeText(context, context.getString(res), Toast.LENGTH_SHORT).show()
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
        MockService.start(context, mockPoint)
        mocking = true
        mockingSince = now
        if (prefs.autoStopAtMillis == 0L && prefs.defaultAutoStopMinutes > 0) {
            prefs.autoStopAtMillis = now + prefs.defaultAutoStopMinutes * 60_000L
        }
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
        if (prefs.autoStopAtMillis == 0L && prefs.defaultAutoStopMinutes > 0) {
            prefs.autoStopAtMillis = now + prefs.defaultAutoStopMinutes * 60_000L
        }
        recordUse(request.points.first(), request.name)
        onMarksEditModeChange(false)
        if (!prefs.batteryGuideShown) {
            prefs.batteryGuideShown = true
            showBatteryGuide = true
        }
        hapticHeavy(context)
        toast(R.string.marks_started)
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
        val pending = pendingStart
        pendingStart = null
        val pendingMarks = pendingMarksWalk
        pendingMarksWalk = null
        when {
            locationGranted && pendingMarks != null -> beginMarksWalk(pendingMarks)
            locationGranted && pending != null -> beginMocking(pending.point, pending.name)
            pendingMarks != null || pending != null -> toast(R.string.location_permission_needed)
        }
    }

    fun startMocking(mockPoint: LocationPoint = point, name: String? = null) {
        if (!mockSelected) return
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

    /** Start a marks walk from the map, through both gates. */
    fun startMarksWalk(points: List<LocationPoint>, disguise: DisguiseSettings, name: String) {
        if (points.isEmpty()) {
            toast(R.string.marks_need_one)
            return
        }
        if (!mockSelected) {
            toast(R.string.route_need_mock_app)
            return
        }
        if (!hasLocationPermission(context)) {
            pendingMarksWalk = PendingMarksWalk(points, disguise, name)
            permissionLauncher.launch(locationPermissions())
            return
        }
        beginMarksWalk(PendingMarksWalk(points, disguise, name))
    }

    fun stopMocking() {
        MockService.stop(context)
        mocking = false
        prefs.autoStopAtMillis = 0L
        hapticHeavy(context)
    }

    /** Add the pin point to the frequent list, or take it off. */
    fun toggleFrequentCurrent() {
        val now = System.currentTimeMillis()
        val existing = frequentPlaces.firstOrNull { samePlace(it.point, point) }
        if (existing != null) {
            val updated = removeFrequentPlace(frequentPlaces, existing.id)
            frequentPlaces = updated
            prefs.saveFrequentPlaces(updated)
            toast(R.string.frequent_removed)
            return
        }
        val added = addFrequentPlace(
            frequentPlaces,
            newSavedPlace(formatPoint(point), point, now)
        )
        if (added == null) {
            toast(R.string.frequent_full)
        } else {
            frequentPlaces = added
            prefs.saveFrequentPlaces(added)
            toast(R.string.frequent_added)
        }
    }

    /** Add a search result to the frequent list. */
    fun addFrequentResult(result: SearchResult) {
        if (isFrequentPlace(frequentPlaces, result.point)) {
            toast(R.string.frequent_already)
            return
        }
        val added = addFrequentPlace(
            frequentPlaces,
            newSavedPlace(result.name, result.point, System.currentTimeMillis())
        )
        if (added == null) {
            toast(R.string.frequent_full)
        } else {
            frequentPlaces = added
            prefs.saveFrequentPlaces(added)
            toast(R.string.frequent_added)
        }
    }


    // A point handed back from the Favorites / History page.
    LaunchedEffect(pendingPoint) {
        pendingPoint?.let { pending ->
            moveMarkerTo(pending.point, true)
            if (pending.startAfter) {
                startMocking(pending.point, pending.name)
            }
            onPendingConsumed()
        }
    }

    // The favorite (if any) for the point the pin is on now.
    val currentFavorite = favorites.firstOrNull { samePlace(it.point, point) }
    val isFrequentNow = isFrequentPlace(frequentPlaces, point)

    ModalNavigationDrawer(
        drawerState = drawerState,
        // Edge swipe would fight map panning: the drawer
        // only opens from the Frequent button.
        gesturesEnabled = false,
        drawerContent = {
            FrequentDrawerContent(
                places = frequentPlaces,
                onUse = { place ->
                    scope.launch { drawerState.close() }
                    moveMarkerTo(place.point, true)
                },
                onRemove = { id ->
                    val updated = removeFrequentPlace(frequentPlaces, id)
                    frequentPlaces = updated
                    prefs.saveFrequentPlaces(updated)
                    toast(R.string.frequent_removed)
                }
            )
        }
    ) {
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
                    actions = {
                        PressIconButton(onClick = { searchActive = !searchActive }) {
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
                    Configuration.getInstance().tileFileSystemCacheMaxBytes =
                        200L * 1024 * 1024
                    val mapView = MapView(ctx).apply {
                        setTileSource(tileSourceFor(tileLayer))
                        setMultiTouchControls(true)
                        setBuiltInZoomControls(false)
                        controller.setZoom(prefs.lastZoom)
                        controller.setCenter(
                            GeoPoint(point.latitude, point.longitude)
                        )
                    }
                    val events = MapEventsOverlay(object : MapEventsReceiver {
                        override fun singleTapConfirmedHelper(p: GeoPoint): Boolean = false
                        override fun longPressHelper(p: GeoPoint): Boolean {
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
                                }
                            } else {
                                moveMarkerTo(LocationPoint(p.latitude, p.longitude), false)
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
                    // redraw them for nothing. A marks walk or
                    // a marks draft takes the stage instead of
                    // the route draft; draft marks stay drawn
                    // even outside marks mode, so the numbered
                    // bubbles never flash away. In jump mode the
                    // "walked" distance is the leg sum up to the
                    // current mark, so the next mark gets the
                    // white ring. On the way back (ping-pong)
                    // the walked part is the return leg, from
                    // the current position to the end.
                    val shownStops = if (marksWalking) {
                        marksWalkStops
                    } else if (routeWalking) {
                        routeWalkStops
                    } else if (routeEditMode) {
                        draftStops
                    } else if (marksEditMode || draftMarks.isNotEmpty()) {
                        draftMarks
                    } else {
                        draftStops
                    }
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
                            } else {
                                searching = true
                                searchJob = scope.launch {
                                    delay(400)
                                    searchResults = searchPlaces(value)
                                    searching = false
                                }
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
                                searchActive = false
                                searchQuery = ""
                                searchResults = emptyList()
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
                                        PressIconButton(
                                            onClick = { addFrequentResult(result) }
                                        ) {
                                            Icon(
                                                if (isFrequentPlace(frequentPlaces, result.point)) Icons.Filled.Star else Icons.Filled.StarBorder,
                                                contentDescription = stringResource(R.string.frequent_add)
                                            )
                                        }
                                    }
                                }
                            }
                        }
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
                                Button(onClick = onOpenRoutes) {
                                    Text(stringResource(R.string.go_to_routes))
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
                                        startMarksWalk(
                                            draftMarks,
                                            prefs.disguiseSettings(),
                                            formatPoint(draftMarks.first())
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                    enabled = draftMarks.isNotEmpty()
                                ) {
                                    Text(stringResource(R.string.marks_start))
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
                                onClick = {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                                    )
                                },
                                modifier = Modifier.padding(top = 12.dp)
                            ) {
                                Text(stringResource(R.string.go_to_settings))
                            }
                        }
                    }
                }
            }

            // Layer switch, top-right of the map. Hidden while
            // the search field or a top banner is showing —
            // they share that corner and it used to sit on top
            // of the search close button and the banner card.
            if (!searchActive && !routeEditMode && !marksEditMode && mockSelected) {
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 16.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Marks mode, straight from the map: no
                        // trip to the marks page first. On, a
                        // long-press adds a mark; off, it moves
                        // the pin again.
                        FilledIconButton(
                            onClick = {
                                onMarksEditModeChange(!marksEditMode)
                                hapticClick(context)
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (marksEditMode) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                }
                            )
                        ) {
                            Icon(Icons.Filled.PushPin, contentDescription = stringResource(R.string.marks_mode))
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
                // and the shortcut grid. The height animates
                // with a bouncy spring, and the expanded part
                // fades in from the bottom. The shortcut
                // buttons are icon-over-label now, two lines,
                // no ellipsis — the old one-line row cut every
                // label to "…".
                val statusText = if (marksWalking) {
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
                val startLabel = if (marksEditMode && draftMarks.isNotEmpty()) {
                    stringResource(R.string.marks_start_with_count, draftMarks.size)
                } else {
                    stringResource(R.string.start_mock)
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                        .animateContentSize(animationSpec = bouncySpring())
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
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
                                            startMarksWalk(
                                                draftMarks,
                                                prefs.disguiseSettings(),
                                                formatPoint(draftMarks.first())
                                            )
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
                            enter = expandVertically(
                                animationSpec = bouncySpring(),
                                expandFrom = Alignment.Bottom
                            ) + fadeIn(),
                            exit = shrinkVertically(
                                animationSpec = bouncySpring(),
                                shrinkTowards = Alignment.Bottom
                            ) + fadeOut()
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
                                Row(
                                    modifier = Modifier.padding(top = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PressOutlinedButton(
                                        onClick = { showCoordinateDialog = true },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.LocationOn, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            stringResource(R.string.input_coordinates),
                                            maxLines = 2
                                        )
                                    }
                                    PressOutlinedButton(
                                        onClick = { toggleFrequentCurrent() },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            if (isFrequentNow) Icons.Filled.Star else Icons.Filled.StarBorder,
                                            contentDescription = null
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            stringResource(
                                                if (isFrequentNow) R.string.frequent_added_label else R.string.frequent_add
                                            ),
                                            maxLines = 2
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.padding(top = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ShortcutButton(
                                        icon = if (currentFavorite != null) Icons.Filled.Star else Icons.Filled.StarBorder,
                                        label = stringResource(R.string.favorite),
                                        onClick = {
                                            if (currentFavorite != null) {
                                                favorites = removeFavorite(favorites, currentFavorite.id)
                                                prefs.saveFavorites(favorites)
                                                toast(R.string.favorite_removed)
                                            } else {
                                                showNameDialog = true
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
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
                                }
                                Row(
                                    modifier = Modifier.padding(top = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ShortcutButton(
                                        icon = Icons.Filled.Schedule,
                                        label = stringResource(R.string.timer),
                                        onClick = onOpenTimers,
                                        modifier = Modifier.weight(1f)
                                    )
                                    ShortcutButton(
                                        icon = Icons.Filled.Route,
                                        label = stringResource(R.string.route),
                                        onClick = onOpenRoutes,
                                        modifier = Modifier.weight(1f)
                                    )
                                    ShortcutButton(
                                        icon = Icons.Filled.PinDrop,
                                        label = stringResource(R.string.marks),
                                        onClick = onOpenMarks,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.padding(top = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PressOutlinedButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Star, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.frequent_title), maxLines = 2)
                                    }
                                    if (mocking) {
                                        PressOutlinedButton(
                                            onClick = { showAutoStopDialog = true },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Filled.Timer, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text(stringResource(R.string.auto_stop), maxLines = 2)
                                        }
                                    }
                                }
                            }
                        }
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

    if (showAutoStopDialog) {
        AutoStopDialog(
            initialMinutes = autoStopRemaining,
            onDismiss = { showAutoStopDialog = false },
            onConfirm = { minutes ->
                showAutoStopDialog = false
                if (minutes == null) {
                    prefs.autoStopAtMillis = 0L
                    autoStopRemaining = null
                    toast(R.string.auto_stop_off)
                } else {
                    prefs.autoStopAtMillis =
                        System.currentTimeMillis() + minutes * 60_000L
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
}

/**
 * One cell of the bottom-sheet shortcut grid: icon over a
 * two-line label, so the text is never cut to "…".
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
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            Icon(icon, contentDescription = null)
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

/** The frequent-places drawer: tap a place to jump to it. */
@Composable
private fun FrequentDrawerContent(
    places: List<SavedPlace>,
    onUse: (SavedPlace) -> Unit,
    onRemove: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(R.string.frequent_title),
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            text = stringResource(
                R.string.frequent_count, places.size, MAX_FREQUENT_PLACES
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
        if (places.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Filled.StarBorder,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.frequent_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        } else {
            LazyColumn(modifier = Modifier.padding(top = 8.dp)) {
                items(places, key = { it.id }) { place ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressable { onUse(place) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = place.name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatPoint(place.point),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        PressIconButton(onClick = { onRemove(place.id) }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.delete)
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
fun CoordinateDialog(
    initial: LocationPoint,
    onDismiss: () -> Unit,
    onConfirm: (LocationPoint) -> Unit
) {
    var latText by remember { mutableStateOf(String.format(java.util.Locale.US, "%.6f", initial.latitude)) }
    var lonText by remember { mutableStateOf(String.format(java.util.Locale.US, "%.6f", initial.longitude)) }
    var error by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.input_coordinates)) },
        text = {
            Column {
                OutlinedTextField(
                    value = latText,
                    onValueChange = { latText = it },
                    label = { Text(stringResource(R.string.latitude)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = lonText,
                    onValueChange = { lonText = it },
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
    var selected by remember { mutableStateOf(initialIndex) }
    var customText by remember {
        mutableStateOf(
            if (initialIndex == 5) (initialMinutes ?: 0).toString() else ""
        )
    }
    var error by remember { mutableStateOf(false) }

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
                    onSelect = { index -> selected = index }
                )
                Spacer(Modifier.height(8.dp))
                CapsuleRow(
                    options = listOf(
                        "30 $minutesLabel" to (selected == 3),
                        "60 $minutesLabel" to (selected == 4),
                        stringResource(R.string.auto_stop_custom) to (selected == 5)
                    ),
                    onSelect = { index -> selected = index + 3 }
                )
                if (selected == 5) {
                    OutlinedTextField(
                        value = customText,
                        onValueChange = { customText = it },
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
