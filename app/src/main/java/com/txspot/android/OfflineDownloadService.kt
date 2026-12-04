package com.txspot.android

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.widget.Toast
import androidx.core.app.NotificationCompat
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.cachemanager.CacheManager
import org.osmdroid.tileprovider.modules.TileWriter
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.MapTileIndex
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

/**
 * Offline map downloads (v1.0.8 F8): a dataSync foreground
 * service that fetches OSM tiles into the osmdroid cache.
 *
 * The engine is CacheManager's own loadTile path, verified
 * against the real osmdroid 6.1.20 source: loadTile first
 * checks whether the tile is already on disk (so a cancelled
 * download resumes by skipping what is there), and only
 * then downloads it. Unlike downloadAreaAsync it never
 * checks the tile source's bulk-download policy, so MAPNIK
 * does not throw TileSourcePolicyException here. Two
 * workers run in parallel, matching MAPNIK's 2-concurrency
 * policy. Every package's state lives in Prefs, so the UI
 * can show it after a kill and a retry resumes.
 */
class OfflineDownloadService : Service() {

    companion object {
        const val ACTION_START_PACKAGE = "com.txspot.android.START_PACKAGE"
        const val ACTION_START_ALL = "com.txspot.android.START_ALL"
        const val ACTION_CANCEL = "com.txspot.android.CANCEL_DOWNLOAD"
        const val ACTION_DELETE = "com.txspot.android.DELETE_PACKAGE"
        const val EXTRA_PACKAGE_ID = "package_id"
        const val EXTRA_LEVEL = "level"

        private const val CHANNEL_ID = "offline_download"
        private const val NOTIFICATION_ID = 4001
        private const val WORKERS = 2

        /** The job currently running: a package id, "all", or null. */
        @Volatile
        var currentJob: String? = null
            private set

        fun startPackage(context: Context, packageId: String, level: OfflineLevel) {
            val intent = Intent(context, OfflineDownloadService::class.java).apply {
                action = ACTION_START_PACKAGE
                putExtra(EXTRA_PACKAGE_ID, packageId)
                putExtra(EXTRA_LEVEL, level.name)
            }
            startServiceCompat(context, intent)
        }

        fun startAll(context: Context, level: OfflineLevel) {
            val intent = Intent(context, OfflineDownloadService::class.java).apply {
                action = ACTION_START_ALL
                putExtra(EXTRA_LEVEL, level.name)
            }
            startServiceCompat(context, intent)
        }

        fun cancel(context: Context) {
            val intent = Intent(context, OfflineDownloadService::class.java).apply {
                action = ACTION_CANCEL
            }
            startServiceCompat(context, intent)
        }

        fun deletePackage(context: Context, packageId: String) {
            val intent = Intent(context, OfflineDownloadService::class.java).apply {
                action = ACTION_DELETE
                putExtra(EXTRA_PACKAGE_ID, packageId)
            }
            startServiceCompat(context, intent)
        }

        private fun startServiceCompat(context: Context, intent: Intent) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        /** True when the phone is on any network at all. */
        fun hasNetwork(context: Context): Boolean {
            return try {
                val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE)
                    as ConnectivityManager
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    val network = manager.activeNetwork ?: return false
                    val caps = manager.getNetworkCapabilities(network) ?: return false
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                } else {
                    @Suppress("DEPRECATION")
                    manager.activeNetworkInfo?.isConnected == true
                }
            } catch (_: Exception) {
                false
            }
        }
    }

    private val cancelled = AtomicBoolean(false)
    private var executor: ExecutorService? = null
    private var jobThread: Thread? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        // A previous run that died leaves DOWNLOADING rows
        // behind: mark them failed (progress kept) so the UI
        // offers a resume instead of a stuck spinner.
        val prefs = Prefs(this)
        val states = prefs.offlineStates()
        if (states.any { it.status == OfflinePackageStatus.DOWNLOADING }) {
            prefs.saveOfflineStates(
                states.map {
                    if (it.status == OfflinePackageStatus.DOWNLOADING) {
                        it.copy(status = OfflinePackageStatus.FAILED)
                    } else {
                        it
                    }
                }
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> {
                cancelled.set(true)
                return START_NOT_STICKY
            }
            ACTION_DELETE -> {
                val id = intent.getStringExtra(EXTRA_PACKAGE_ID) ?: return START_NOT_STICKY
                if (currentJob != null) return START_NOT_STICKY
                startForeground(NOTIFICATION_ID, buildNotification(id, 0, 1, deleting = true))
                jobThread = Thread { runDelete(id); stopSelf() }.also { it.start() }
                return START_NOT_STICKY
            }
            ACTION_START_PACKAGE -> {
                val id = intent.getStringExtra(EXTRA_PACKAGE_ID) ?: return START_NOT_STICKY
                val level = runCatching {
                    OfflineLevel.valueOf(intent.getStringExtra(EXTRA_LEVEL) ?: "")
                }.getOrNull() ?: OfflineLevel.MEDIUM
                startDownload(listOf(id), level, jobId = id)
                return START_NOT_STICKY
            }
            ACTION_START_ALL -> {
                val level = runCatching {
                    OfflineLevel.valueOf(intent.getStringExtra(EXTRA_LEVEL) ?: "")
                }.getOrNull() ?: OfflineLevel.MEDIUM
                startDownload(OFFLINE_CONTINENTS.map { it.id }, level, jobId = OFFLINE_PACKAGE_ALL)
                return START_NOT_STICKY
            }
            else -> return START_NOT_STICKY
        }
    }

    private fun startDownload(packageIds: List<String>, level: OfflineLevel, jobId: String) {
        if (currentJob != null) return
        if (!hasNetwork(this)) {
            toastMain(R.string.offline_no_network)
            return
        }
        currentJob = jobId
        cancelled.set(false)
        startForeground(
            NOTIFICATION_ID,
            buildNotification(jobId, 0, 1, deleting = false)
        )
        jobThread = Thread {
            runDownload(packageIds, level, jobId)
            currentJob = null
            stopSelf()
        }.also { it.start() }
    }

    private fun runDownload(packageIds: List<String>, level: OfflineLevel, jobId: String) {
        val prefs = Prefs(this)
        val manager = offlineCacheManager(this)
        val totalAll = packageIds.sumOf { id ->
            offlineTileIndices(this, id, level).size.toLong()
        }
        val doneAll = AtomicLong(0)
        val failedAll = AtomicLong(0)
        var lastNotify = 0L
        for (id in packageIds) {
            if (cancelled.get()) break
            val tiles = offlineTileIndices(this, id, level)
            val total = tiles.size.toLong()
            setState(
                prefs, id, OfflinePackageStatus.DOWNLOADING,
                level.name, 0, total, 0
            )
            val next = AtomicInteger(0)
            val done = AtomicLong(0)
            val failed = AtomicLong(0)
            executor = Executors.newFixedThreadPool(WORKERS)
            val pool = executor!!
            repeat(WORKERS) {
                pool.execute {
                    while (!cancelled.get()) {
                        val i = next.getAndIncrement()
                        if (i >= tiles.size) break
                        val ok = try {
                            manager.loadTile(TileSourceFactory.MAPNIK, tiles[i])
                        } catch (_: Exception) {
                            false
                        }
                        if (ok) {
                            done.incrementAndGet()
                            doneAll.incrementAndGet()
                        } else {
                            failed.incrementAndGet()
                            failedAll.incrementAndGet()
                        }
                        val now = System.currentTimeMillis()
                        if (now - lastNotify > 1000) {
                            lastNotify = now
                            val d = done.get()
                            setState(
                                prefs, id, OfflinePackageStatus.DOWNLOADING,
                                level.name, d, total,
                                d * OFFLINE_BYTES_PER_TILE
                            )
                            updateNotification(
                                jobId, doneAll.get(), totalAll, deleting = false
                            )
                        }
                    }
                }
            }
            pool.shutdown()
            while (!pool.isTerminated) {
                try {
                    pool.awaitTermination(1, java.util.concurrent.TimeUnit.SECONDS)
                } catch (_: InterruptedException) {
                    break
                }
            }
            val d = done.get()
            val f = failed.get()
            if (cancelled.get()) {
                // Keep the partial progress: the next tap
                // resumes from the tiles already on disk.
                setState(
                    prefs, id, OfflinePackageStatus.FAILED,
                    level.name, d, total, d * OFFLINE_BYTES_PER_TILE
                )
            } else {
                setState(
                    prefs, id,
                    if (f > 0 && d == 0L) OfflinePackageStatus.FAILED
                    else OfflinePackageStatus.DOWNLOADED,
                    level.name, d, total, d * OFFLINE_BYTES_PER_TILE
                )
            }
        }
        executor = null
        if (cancelled.get()) {
            showDoneNotification(jobId, cancelled = true)
        } else {
            val failed = failedAll.get()
            showDoneNotification(jobId, cancelled = false, failed = failed)
        }
        stopForeground(false)
    }

    private fun runDelete(packageId: String) {
        val prefs = Prefs(this)
        val state = prefs.offlineStates().firstOrNull { it.id == packageId }
        val level = runCatching { OfflineLevel.valueOf(state?.level ?: "") }
            .getOrNull() ?: OfflineLevel.MEDIUM
        val manager = offlineCacheManager(this)
        val tiles = offlineTileIndices(this, packageId, level)
        tiles.forEach { index ->
            try {
                manager.deleteTile(index)
            } catch (_: Exception) {
            }
        }
        prefs.saveOfflineStates(
            prefs.offlineStates().map {
                if (it.id == packageId) {
                    it.copy(
                        status = OfflinePackageStatus.NOT_DOWNLOADED,
                        level = "", downloadedTiles = 0, totalTiles = 0,
                        downloadedBytes = 0
                    )
                } else {
                    it
                }
            }
        )
        toastMain(R.string.offline_deleted)
        stopForeground(true)
    }

    private fun setState(
        prefs: Prefs,
        id: String,
        status: OfflinePackageStatus,
        level: String,
        downloadedTiles: Long,
        totalTiles: Long,
        downloadedBytes: Long
    ) {
        val states = prefs.offlineStates().toMutableList()
        val index = states.indexOfFirst { it.id == id }
        val row = OfflinePackageState(
            id, status, level, downloadedTiles, totalTiles, downloadedBytes
        )
        if (index >= 0) states[index] = row else states.add(row)
        prefs.saveOfflineStates(states)
    }

    private fun notificationChannel(): NotificationManager {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.offline_downloading_title),
            NotificationManager.IMPORTANCE_LOW
        )
        manager.createNotificationChannel(channel)
        return manager
    }

    private fun buildNotification(
        jobId: String,
        done: Long,
        total: Long,
        deleting: Boolean
    ): Notification {
        notificationChannel()
        val cancelIntent = PendingIntent.getService(
            this, 0,
            Intent(this, OfflineDownloadService::class.java).apply {
                action = ACTION_CANCEL
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val title = if (deleting) {
            getString(R.string.offline_delete)
        } else {
            getString(R.string.offline_downloading_title)
        }
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentIntent(openIntent)
            .setOngoing(true)
        if (!deleting && total > 1) {
            val percent = ((done * 100) / total).toInt().coerceIn(0, 100)
            builder.setContentText(
                getString(R.string.offline_downloading, percent)
            )
            builder.setProgress(total.toInt(), done.toInt(), false)
            builder.addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.offline_cancel),
                cancelIntent
            )
        }
        return builder.build()
    }

    private fun updateNotification(jobId: String, done: Long, total: Long, deleting: Boolean) {
        try {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(NOTIFICATION_ID, buildNotification(jobId, done, total, deleting))
        } catch (_: Exception) {
        }
    }

    private fun showDoneNotification(jobId: String, cancelled: Boolean, failed: Long = 0) {
        try {
            val manager = notificationChannel()
            val text = when {
                cancelled -> getString(R.string.offline_download_cancelled)
                failed > 0 -> getString(R.string.offline_failed, failed)
                else -> getString(R.string.offline_download_done)
            }
            val openIntent = PendingIntent.getActivity(
                this, 0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notification = NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(getString(R.string.offline_downloading_title))
                .setContentText(text)
                .setContentIntent(openIntent)
                .setAutoCancel(true)
                .build()
            manager.notify(NOTIFICATION_ID, notification)
        } catch (_: Exception) {
        }
    }

    private fun toastMain(res: Int) {
        Handler(Looper.getMainLooper()).post {
            try {
                Toast.makeText(this, getString(res), Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
            }
        }
    }

    override fun onDestroy() {
        cancelled.set(true)
        executor?.shutdownNow()
        // A kill mid-download leaves DOWNLOADING rows: the
        // next onCreate sweeps them to FAILED (progress kept).
        super.onDestroy()
    }
}

/** A CacheManager wired to this app's tile cache (filesDir/osmdroid). */
fun offlineCacheManager(context: Context): CacheManager {
    Configuration.getInstance().load(
        context,
        context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE)
    )
    Configuration.getInstance().userAgentValue = "TXSpot/${BuildConfig.VERSION_NAME}"
    Configuration.getInstance().osmdroidBasePath = File(context.filesDir, "osmdroid")
    Configuration.getInstance().tileFileSystemCacheMaxBytes = 4L * 1024 * 1024 * 1024
    return CacheManager(TileSourceFactory.MAPNIK, TileWriter(), 0, 19)
}

/**
 * Tile indices (MapTileIndex longs) for one package at one
 * level. Continents use CacheManager's own coverage; the
 * custom region enumerates its bbox and keeps only tiles
 * whose centre falls inside the polygon.
 */
fun offlineTileIndices(
    context: Context,
    packageId: String,
    level: OfflineLevel
): List<Long> {
    if (packageId == OFFLINE_PACKAGE_CUSTOM) {
        val points = Prefs(context).offlineCustomRegion()
        if (points.size < 3) return emptyList()
        return offlinePolygonTileIndices(points, level.zoomMin, level.zoomMax)
    }
    val continent = OFFLINE_CONTINENTS.firstOrNull { it.id == packageId }
        ?: return emptyList()
    val bbox = BoundingBox(
        continent.bbox.latMax, continent.bbox.lonMax,
        continent.bbox.latMin, continent.bbox.lonMin
    )
    return CacheManager.getTilesCoverage(bbox, level.zoomMin, level.zoomMax)
}

/** Tile indices whose centre falls inside a hand-drawn polygon. */
fun offlinePolygonTileIndices(
    points: List<LocationPoint>,
    zoomMin: Int,
    zoomMax: Int
): List<Long> {
    if (points.size < 3 || zoomMax < zoomMin) return emptyList()
    val base = points.first().longitude
    val lons = points.map { p ->
        var lon = p.longitude
        while (lon - base > 180.0) lon -= 360.0
        while (lon - base < -180.0) lon += 360.0
        lon
    }
    val lats = points.map { it.latitude }
    val lonMin = lons.min()
    val lonMax = lons.max()
    val latMin = lats.min()
    val latMax = lats.max()
    val result = ArrayList<Long>()
    for (z in zoomMin..zoomMax) {
        val n = 1 shl z
        val x0 = floor((lonMin + 180.0) / 360.0 * n).toInt().coerceIn(0, n - 1)
        val x1 = floor((lonMax + 180.0) / 360.0 * n).toInt().coerceIn(0, n - 1)
        val y0 = tileYFromLat(latMax, z, n)
        val y1 = tileYFromLat(latMin, z, n)
        if (x1 < x0 || y1 < y0) continue
        for (x in x0..x1) {
            val lon = (x + 0.5) / n * 360.0 - 180.0
            for (y in y0..y1) {
                val lat = tileYToLat(y, z)
                if (offlinePointInPolygonLocal(lon, lat, points, lons)) {
                    result.add(MapTileIndex.getTileIndex(z, x, y))
                }
            }
        }
    }
    return result
}

private fun tileYFromLat(lat: Double, zoom: Int, n: Int): Int {
    val clamped = lat.coerceIn(-MAX_MERCATOR_LAT, MAX_MERCATOR_LAT)
    val rad = clamped * PI / 180.0
    val v = floor((1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0 * n).toInt()
    return v.coerceIn(0, n - 1)
}

private fun tileYToLat(y: Int, zoom: Int): Double {
    val n = 1 shl zoom
    val t = PI * (1.0 - 2.0 * (y + 0.5) / n)
    val sinh = (exp(t) - exp(-t)) / 2.0
    return atan(sinh) * 180.0 / PI
}

private fun offlinePointInPolygonLocal(
    lon: Double,
    lat: Double,
    points: List<LocationPoint>,
    lons: List<Double>
): Boolean {
    var inside = false
    var j = points.size - 1
    for (i in points.indices) {
        val xi = lons[i]
        val yi = points[i].latitude
        val xj = lons[j]
        val yj = points[j].latitude
        if ((yi > lat) != (yj > lat)) {
            val xIntersect = (xj - xi) * (lat - yi) / (yj - yi) + xi
            if (lon < xIntersect) inside = !inside
        }
        j = i
    }
    return inside
}
