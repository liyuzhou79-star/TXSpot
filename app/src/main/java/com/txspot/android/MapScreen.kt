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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PinDrop
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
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
 * the bottom — zoom buttons, city chips and the bottom card in
 * one bottom-anchored column, so the card can never cover the
 * buttons above it. The bottom card holds the coordinates, the
 * Start/Stop button, the status line and the shortcuts to the
 * favorites, history, timers, routes and marks pages.
 */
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
    var hiddenCities by remember { mutableStateOf(prefs.hiddenCities) }
    var showNameDialog by remember { mutableStateOf(false) }
    // A Start tap that arrived before the permission came back.
    var pendingStart by remember { mutableStateOf<PendingPoint?>(null) }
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
    // Signature of the route overlays currently drawn, so a
    // search keystroke does not rebuild them for nothing.
    // Plain refs, not snapshot state: the AndroidView update
    // block writes them outside composition.
    val routeOverlayState = remember { RouteOverlayState() }

    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var markerRef by remember { mutableStateOf<Marker?>(null) }

    // Refresh the "mock app selected" flag every time the screen
    // comes back — the user may have just picked it in Settings.
    LaunchedEffect(Unit) {
        mockSelected = MockManager.isMockAppSelected(context)
        mocking = MockService.isRunning
        favorites = prefs.favorites()
        hiddenCities = prefs.hiddenCities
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
                    prefs.saveLastPoint(point)
                    mocking = MockService.isRunning
                } else if (MockService.isRouteWalking) {
                    routeWalking = true
                    routeWalked = MockService.routeDistanceCovered
                    routeTotal = MockService.routeTotalLength
                    routeWalkName = MockService.routeName
                    routeWalkStops = MockService.routeStopsSnapshot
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
    }

    // Declared after beginMocking: the callback calls it,
    // and a local fun cannot be seen from a val declared
    // before it.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val locationGranted =
            result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val pending = pendingStart
        pendingStart = null
        if (locationGranted && pending != null) {
            beginMocking(pending.point, pending.name)
        } else if (pending != null) {
            toast(R.string.location_permission_needed)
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

    fun stopMocking() {
        MockService.stop(context)
        mocking = false
        prefs.autoStopAtMillis = 0L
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

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = { searchActive = !searchActive }) {
                        Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.search))
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings))
                    }
                }
            )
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
                    // the route draft; in jump mode the "walked"
                    // distance is the leg sum up to the current
                    // mark, so the next mark gets the white ring.
                    val shownStops = if (marksWalking) {
                        marksWalkStops
                    } else if (routeWalking) {
                        routeWalkStops
                    } else if (marksEditMode) {
                        draftMarks
                    } else {
                        draftStops
                    }
                    val walkedMeters = if (marksWalking) {
                        if (MockService.marksMoveMode == MOVE_JUMP) {
                            cumulativeDistanceToIndex(marksWalkStops, marksWalkIndex).toInt()
                        } else {
                            marksWalked.toInt()
                        }
                    } else if (routeWalking) {
                        routeWalked.toInt()
                    } else {
                        -1
                    }
                    val walking = marksWalking || routeWalking
                    val key = buildString {
                        append(shownStops.joinToString(";") {
                            String.format(
                                java.util.Locale.US, "%.6f,%.6f",
                                it.latitude, it.longitude
                            )
                        })
                        append("#").append(walkedMeters)
                        append("#").append(walking)
                    }
                    if (key != routeOverlayState.key) {
                        routeOverlayState.key = key
                        mapView.overlays.removeAll(routeOverlayState.overlays)
                        routeOverlayState.overlays = buildRouteOverlays(
                            mapView, context, shownStops, walkedMeters,
                            walking, routeLineColor, routeWalkedColor,
                            routeWalkedColor, routeBubbleTextColor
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
                                    TextButton(
                                        onClick = {
                                            moveMarkerTo(result.point, true)
                                            searchActive = false
                                            searchQuery = ""
                                            searchResults = emptyList()
                                        },
                                        modifier = Modifier.fillMaxWidth()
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
                            Row(modifier = Modifier.padding(top = 12.dp)) {
                                OutlinedButton(onClick = { onMarksEditModeChange(false) }) {
                                    Text(stringResource(R.string.route_done_editing))
                                }
                                Spacer(Modifier.width(8.dp))
                                Button(onClick = onOpenMarks) {
                                    Text(stringResource(R.string.go_to_marks))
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
            // zoom buttons, then the city chips, then the
            // bottom card. Nothing is positioned with a fixed
            // offset any more, so a taller card can never
            // cover the buttons above it.
            val cities = visibleCities(hiddenCities)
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
                        FilledIconButton(onClick = { mapViewRef?.controller?.zoomIn() }) {
                            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.zoom_in))
                        }
                        FilledIconButton(onClick = { mapViewRef?.controller?.zoomOut() }) {
                            Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.zoom_out))
                        }
                    }
                }
                // Common-city chips. Hidden entirely when the
                // user switched every city off.
                if (cities.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(cities, key = { it.key }) { city ->
                            AssistChip(
                                onClick = {
                                    moveMarkerTo(city.point, true)
                                },
                                label = { Text(stringResource(city.nameRes)) }
                            )
                        }
                    }
                }

                // Bottom card: coordinates + Start/Stop + status.
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                        if (mocking) {
                            Button(onClick = ::stopMocking) {
                                Text(stringResource(R.string.stop))
                            }
                        } else {
                            Button(
                                onClick = { startMocking() },
                                enabled = mockSelected
                            ) {
                                Text(stringResource(R.string.start_mock))
                            }
                        }
                    }
                    Text(
                        text = if (marksWalking) {
                            stringResource(R.string.marks_walking, marksWalkName ?: "") +
                                " · " + stringResource(
                                    R.string.marks_status_short,
                                    marksWalkIndex + 1,
                                    marksWalkStops.size
                                )
                        } else if (routeWalking) {
                            val remaining = remainingMeters(routeWalkStops, routeWalked)
                            stringResource(R.string.route_walking, routeWalkName ?: "") +
                                " · " + stringResource(
                                    R.string.route_status_short,
                                    stationIndexAtDistance(routeWalkStops, routeWalked),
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
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Row(modifier = Modifier.padding(top = 8.dp)) {
                        OutlinedButton(onClick = { showCoordinateDialog = true }) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.input_coordinates))
                        }
                    }
                    Row(
                        modifier = Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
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
                        ) {
                            Icon(
                                if (currentFavorite != null) Icons.Filled.Star else Icons.Filled.StarBorder,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.favorite),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenFavorites,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.CollectionsBookmark, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.favorites),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenHistory,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.History, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.history),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenTimers,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Schedule, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.timer),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenRoutes,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Route, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.route),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenMarks,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.PinDrop, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.marks),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (mocking) {
                            OutlinedButton(
                                onClick = { showAutoStopDialog = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Timer, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    stringResource(R.string.auto_stop),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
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
    bubbleTextColor: Int
): List<Overlay> {
    if (stops.isEmpty()) return emptyList()
    val out = ArrayList<Overlay>()
    if (stops.size >= 2) {
        val full = Polyline().apply {
            setPoints(stops.map { GeoPoint(it.latitude, it.longitude) })
            outlinePaint.color = lineColor
            outlinePaint.strokeWidth = 8f
            outlinePaint.style = Paint.Style.STROKE
            outlinePaint.isAntiAlias = true
        }
        out.add(full)
        if (walking && walkedMeters > 0) {
            val walkedPoints = subRoutePoints(stops, walkedMeters.toDouble())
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
    }
    val targetStation =
        if (walking) stationIndexAtDistance(stops, walkedMeters.toDouble()) else -1
    stops.forEachIndexed { index, stop ->
        val marker = Marker(mapView).apply {
            position = GeoPoint(stop.latitude, stop.longitude)
            icon = numberedStopIcon(
                context, index + 1, index + 1 == targetStation,
                bubbleColor, bubbleTextColor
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
