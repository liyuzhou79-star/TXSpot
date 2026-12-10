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
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.MapTileIndex
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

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
        const val EXTRA_LAYERS = "layers"

        private const val CHANNEL_ID = "offline_download"
        private const val NOTIFICATION_ID = 4001
        private const val WORKERS = 2

        /**
         * One tile may never block the job: each loadTile
         * attempt gets this many seconds, then counts as
         * failed and the loop moves on (v1.0.11 F2).
         */
        private const val TILE_TIMEOUT_SECONDS = 30L

        /**
         * This many failed tiles in a row means the tile
         * server is not answering at all: stop the whole
         * package instead of grinding through it one
         * timeout at a time (v1.0.11 F2).
         */
        private const val CONSECUTIVE_FAILURE_LIMIT = 20

        /** The job currently running: a package id, "all", or null. */
        @Volatile
        var currentJob: String? = null
            private set

        /**
         * A delete currently running: a package id, or null.
         * Deletes do not set currentJob, so without this a
         * download could start mid-delete — and the
         * delete's stopForeground(true) at the end would
         * yank the download out of the foreground — and
         * two deletes could run at once (v1.0.10 F1).
         */
        @Volatile
        var deletingJob: String? = null
            private set

        /**
         * A backup import is swapping the live tile tree
         * (v1.0.89 F1): SettingsScreen raises this for the
         * rename phase only, after the slow copy, and
         * clears it in the finally. A download or a delete
         * that starts mid-swap writes into — or deletes
         * from — a tree that is being renamed away: its
         * tiles land in the backup tree and are deleted
         * with it, while its counter already counted them
         * and its final row still claims DOWNLOADED.
         */
        @Volatile
        var tilesSwapping: Boolean = false

        /**
         * A backup export is walking the live tile tree
         * into a zip (v1.0.89 F2): SettingsScreen raises
         * this around writeBackupZip and clears it in the
         * finally. A download that starts mid-walk writes
         * a tile straight to its final path while the
         * export copies it — half a tile lands in the zip,
         * and loadTile trusts mere existence, so the
         * broken tile counts as downloaded forever.
         */
        @Volatile
        var tilesExporting: Boolean = false

        fun startPackage(
            context: Context,
            packageId: String,
            level: OfflineLevel,
            layers: Set<String> = setOf(OFFLINE_LAYER_STANDARD)
        ) {
            val intent = Intent(context, OfflineDownloadService::class.java).apply {
                action = ACTION_START_PACKAGE
                putExtra(EXTRA_PACKAGE_ID, packageId)
                putExtra(EXTRA_LEVEL, level.name)
                putExtra(EXTRA_LAYERS, offlineLayersString(layers))
            }
            startServiceCompat(context, intent)
        }

        fun startAll(
            context: Context,
            level: OfflineLevel,
            layers: Set<String> = setOf(OFFLINE_LAYER_STANDARD)
        ) {
            val intent = Intent(context, OfflineDownloadService::class.java).apply {
                action = ACTION_START_ALL
                putExtra(EXTRA_LEVEL, level.name)
                putExtra(EXTRA_LAYERS, offlineLayersString(layers))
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

        /**
         * True when the phone is on any network at all.
         *
         * v1.0.9 F11: this used to ask activeNetwork /
         * getNetworkCapabilities and nothing else — but
         * both calls need ACCESS_NETWORK_STATE, which the
         * manifest never declared, so they always came
         * back null and every download reported "no
         * network" on a phone that was plainly online.
         * The permission is declared now; the check also
         * falls back to the legacy activeNetworkInfo when
         * the modern call says nothing, instead of
         * trusting one null as "offline".
         */
        fun hasNetwork(context: Context): Boolean {
            return try {
                val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE)
                    as ConnectivityManager
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    val network = manager.activeNetwork
                    if (network != null) {
                        val caps = manager.getNetworkCapabilities(network)
                        if (caps != null) {
                            return caps.hasCapability(
                                NetworkCapabilities.NET_CAPABILITY_INTERNET
                            )
                        }
                    }
                }
                @Suppress("DEPRECATION")
                manager.activeNetworkInfo?.isConnected == true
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
                // Setting the flag alone does not stop a
                // worker parked inside loadTile (v1.0.11
                // F2): interrupt the pool and the thread
                // that is waiting on it, so Cancel works
                // within a second instead of never.
                executor?.shutdownNow()
                jobThread?.interrupt()
                if (currentJob == null && deletingJob == null) {
                    // No job is running: the service is not
                    // in the foreground, so a service started
                    // with startForegroundService would die
                    // with ForegroundServiceDidNotStartInTime
                    // about 5 s later (v1.0.15 F1). A running
                    // job is already foreground and stops the
                    // service itself when it winds down.
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_DELETE -> {
                val id = intent.getStringExtra(EXTRA_PACKAGE_ID) ?: return START_NOT_STICKY
                if (currentJob != null || deletingJob != null) {
                    // Same silent-drop class as v1.0.9 F7: a
                    // tap that does nothing and says nothing
                    // (v1.0.10 F1).
                    toastMain(R.string.offline_delete_busy)
                    return START_NOT_STICKY
                }
                if (!canStartTileJob(currentJob, deletingJob, tilesSwapping, tilesExporting)) {
                    // A backup is swapping or exporting the
                    // tile tree (v1.0.89 F1/F2): deleting by
                    // path now would eat the imported tiles
                    // at the same indices. No job is running,
                    // so the service never went foreground —
                    // stop it, or the startForegroundService
                    // that woke it dies with
                    // ForegroundServiceDidNotStartInTime
                    // about 5 s later (v1.0.15 F1).
                    toastMain(R.string.offline_tile_busy)
                    stopSelf()
                    return START_NOT_STICKY
                }
                deletingJob = id
                startForeground(NOTIFICATION_ID, buildNotification(id, 0, 1, deleting = true))
                jobThread = Thread {
                    try {
                        runDelete(id)
                    } finally {
                        deletingJob = null
                        stopSelf()
                    }
                }.also { it.start() }
                return START_NOT_STICKY
            }
            ACTION_START_PACKAGE -> {
                val id = intent.getStringExtra(EXTRA_PACKAGE_ID) ?: return START_NOT_STICKY
                val level = runCatching {
                    OfflineLevel.valueOf(intent.getStringExtra(EXTRA_LEVEL) ?: "")
                }.getOrNull() ?: OfflineLevel.MEDIUM
                val layers = offlineLayersSet(intent.getStringExtra(EXTRA_LAYERS) ?: "")
                startDownload(listOf(id), level, layers, jobId = id)
                return START_NOT_STICKY
            }
            ACTION_START_ALL -> {
                val level = runCatching {
                    OfflineLevel.valueOf(intent.getStringExtra(EXTRA_LEVEL) ?: "")
                }.getOrNull() ?: OfflineLevel.MEDIUM
                val layers = offlineLayersSet(intent.getStringExtra(EXTRA_LAYERS) ?: "")
                startDownload(
                    OFFLINE_CONTINENTS.map { it.id }, level, layers,
                    jobId = OFFLINE_PACKAGE_ALL
                )
                return START_NOT_STICKY
            }
            else -> return START_NOT_STICKY
        }
    }

    private fun startDownload(
        packageIds: List<String>,
        level: OfflineLevel,
        layers: Set<String>,
        jobId: String
    ) {
        if (currentJob != null) {
            // The UI guards this too, but a tap that slips
            // through the 1 s state lag must say so instead
            // of vanishing silently (v1.0.9 F7).
            toastMain(R.string.offline_downloading_other)
            return
        }
        if (deletingJob != null) {
            // A download started mid-delete would lose
            // its foreground status when the delete ends
            // (v1.0.10 F1).
            toastMain(R.string.offline_download_delete_busy)
            return
        }
        if (!hasNetwork(this)) {
            toastMain(R.string.offline_no_network)
            // The service was started with
            // startForegroundService and never went
            // foreground: without stopSelf it lingers
            // and the system kills the app with
            // ForegroundServiceDidNotStartInTime about
            // 5 s later (v1.0.15 F1). The race is real:
            // the UI checks the network before opening
            // the level dialog, but the network can drop
            // while the dialog is open.
            stopSelf()
            return
        }
        if (!canStartTileJob(currentJob, deletingJob, tilesSwapping, tilesExporting)) {
            // A backup is swapping or exporting the tile
            // tree (v1.0.89 F1/F2): writing tiles into it
            // now would land them in a tree that is being
            // renamed away or copied half-written into a
            // zip. The two job checks above already
            // returned, so no job holds the foreground —
            // stopSelf for the same reason as the
            // no-network branch just above.
            toastMain(R.string.offline_tile_busy)
            stopSelf()
            return
        }
        currentJob = jobId
        cancelled.set(false)
        startForeground(
            NOTIFICATION_ID,
            buildNotification(jobId, 0, 1, deleting = false)
        )
        jobThread = Thread {
            try {
                runDownload(packageIds, level, layers, jobId)
            } finally {
                // A throw inside runDownload used to leave
                // currentJob set forever, so every later
                // download silently did nothing until the
                // process was killed (v1.0.9 F4).
                currentJob = null
                stopSelf()
            }
        }.also { it.start() }
    }

    private fun runDownload(
        packageIds: List<String>,
        level: OfflineLevel,
        layers: Set<String>,
        jobId: String
    ) {
        val prefs = Prefs(this)
        // One CacheManager per layer: the tile indices are
        // the same grid, only the tile server (and the
        // cache folder) differs (v1.0.9 F12).
        val managers = layers.map { layer ->
            offlineCacheManager(this, tileSourceForLayer(layer))
        }
        val layerList = layers.toList()
        val totalAll = packageIds.sumOf { id ->
            offlineTileLayerTotal(
                offlineTileIndices(this, id, level).size.toLong(), layers
            )
        }
        val doneAll = AtomicLong(0)
        val failedAll = AtomicLong(0)
        var lastNotify = 0L
        for (id in packageIds) {
            if (cancelled.get()) break
            // The custom region is read once per package
            // and snapshotted into the row (v1.0.47 F3):
            // if the user redraws the region mid-download,
            // the tiles and the delete both still refer to
            // what was actually downloaded.
            val customPoints = if (id == OFFLINE_PACKAGE_CUSTOM) {
                prefs.offlineCustomRegion()
            } else {
                null
            }
            val regionJson = customPoints?.let { offlineRegionJson(it) } ?: ""
            val tiles = offlineTileIndices(this, id, level, customPoints)
            // Downgrading the detail level (v1.0.63 F3):
            // the delete path only enumerates the stored
            // level, so tiles above the new max zoom would
            // sit orphaned on disk after a later delete —
            // the row says not downloaded while the cache
            // total still counts them and the map still
            // shows them. Drop them now, on the job
            // thread, before the row is rewritten — using
            // the OLD layers, because a layer dropped at
            // the same time orphans the same way. Only
            // the surplus levels go; the new level's
            // tiles are untouched, and an upgrade or a
            // same-level re-download purges nothing.
            val existingRow = prefs.offlineStates().firstOrNull { it.id == id }
            // Whether the pre-download purge below actually
            // started deleting tiles (v1.1.1 F1): only then
            // does a cancel need to rewrite the row — a
            // cancel during the enumeration leaves the old
            // row accurate, so it stays untouched.
            var purging = false
            val surplusRange = offlineSurplusZoomRange(
                existingRow?.level ?: "", level
            )
            if (surplusRange != null && !cancelled.get()) {
                val surplus = offlineTileIndicesForZoomRange(
                    this, id, surplusRange.first, surplusRange.last, customPoints
                )
                val oldLayers = offlineLayersSet(existingRow?.layers ?: "")
                purging = true
                for (layer in oldLayers) {
                    if (cancelled.get()) break
                    val manager = offlineCacheManager(this, tileSourceForLayer(layer))
                    for (index in surplus) {
                        if (cancelled.get()) break
                        try {
                            manager.deleteTile(index)
                        } catch (_: Exception) {
                        }
                    }
                }
            }
            // Dropping a layer, or redrawing the custom
            // region smaller (v1.0.75 F1/F2): the delete
            // path only enumerates the stored layers and
            // the stored region snapshot, so tiles the new
            // download no longer references would sit
            // orphaned on disk — counted in the cache
            // total, still shown on the map, never
            // deleted. Purge them now, before the row is
            // rewritten: a dropped layer loses its whole
            // old enumeration, a kept layer only the
            // tiles outside the new one. The old
            // enumeration comes from the stored snapshot
            // (v1.0.47 F3), not the redrawn region, or
            // the old region's tiles would be missed the
            // same way. Only when something was actually
            // downloaded before; a continent's bbox never
            // changes, so it only runs there when a layer
            // was dropped.
            val oldLayers = offlineLayersSet(existingRow?.layers ?: "")
            if ((existingRow?.downloadedTiles ?: 0L) > 0L &&
                (oldLayers != layers || id == OFFLINE_PACKAGE_CUSTOM) &&
                !cancelled.get()
            ) {
                val oldLevel = runCatching {
                    OfflineLevel.valueOf(existingRow?.level ?: "")
                }.getOrNull() ?: OfflineLevel.MEDIUM
                val oldPoints = if (id == OFFLINE_PACKAGE_CUSTOM) {
                    existingRow?.region?.takeIf { it.isNotEmpty() }
                        ?.let { offlineRegionPoints(it) }
                        ?.takeIf { it.size >= 3 }
                        ?: customPoints
                } else {
                    null
                }
                val stale = offlineStaleTiles(
                    offlineTileIndicesForZoomRange(
                        this, id, oldLevel.zoomMin, oldLevel.zoomMax, oldPoints
                    ).toSet(),
                    tiles.toSet(),
                    oldLayers,
                    layers
                )
                if (stale.isNotEmpty()) purging = true
                for ((layer, indices) in stale) {
                    if (cancelled.get()) break
                    val manager = offlineCacheManager(this, tileSourceForLayer(layer))
                    for (index in indices) {
                        if (cancelled.get()) break
                        try {
                            manager.deleteTile(index)
                        } catch (_: Exception) {
                        }
                    }
                }
            }
            // Cancelled while the pre-download purge was
            // running (v1.1.1 F1): the row still describes
            // the previous download — a DOWNLOADING row at
            // 0 here would wipe its finished progress
            // while the tiles are still on disk, and the
            // workers would exit at once and land the row
            // as FAILED with 0 tiles. Keep the previous
            // progress and mark the row failed instead, so
            // the row never claims DOWNLOADED while the
            // purge already dropped tiles, and the next tap
            // resumes from the tiles that are there. When
            // the purge never deleted anything (cancelled
            // during the enumeration), leave the row alone.
            if (cancelled.get()) {
                if (purging) {
                    offlineCancelledPurgeRow(existingRow)?.let { row ->
                        setState(
                            prefs, id, row.status, row.level,
                            row.downloadedTiles, row.totalTiles,
                            row.downloadedBytes,
                            offlineLayersSet(row.layers), row.region
                        )
                    }
                }
                break
            }
            // One job per (tile, layer): the two workers
            // pull from the same atomic counter.
            val total = offlineTileLayerTotal(tiles.size.toLong(), layers)
            setState(
                prefs, id, OfflinePackageStatus.DOWNLOADING,
                level.name, 0, total, 0, layers, regionJson
            )
            val next = AtomicInteger(0)
            val done = AtomicLong(0)
            val failed = AtomicLong(0)
            // A tile attempt that never returns must not
            // park the whole job at 98% (v1.0.11 F2): each
            // loadTile runs on this side pool with a 30 s
            // cap, and too many failures in a row abort
            // the package instead of grinding on.
            val attemptPool = Executors.newCachedThreadPool()
            val consecutiveFailed = AtomicInteger(0)
            val abortPackage = AtomicBoolean(false)
            executor = Executors.newFixedThreadPool(WORKERS)
            val pool = executor!!
            repeat(WORKERS) {
                pool.execute {
                    while (!cancelled.get() && !abortPackage.get()) {
                        val i = next.getAndIncrement()
                        if (i >= total) break
                        val tileIndex = tiles[(i / layerList.size).coerceIn(0, tiles.size - 1)]
                        val layerIndex = (i % layerList.size).coerceIn(0, managers.size - 1)
                        val ok = try {
                            val future = attemptPool.submit<Boolean> {
                                managers[layerIndex].loadTile(
                                    tileSourceForLayer(layerList[layerIndex]), tileIndex
                                )
                            }
                            try {
                                future.get(TILE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                            } catch (_: TimeoutException) {
                                future.cancel(true)
                                false
                            }
                        } catch (_: Exception) {
                            false
                        }
                        if (ok) {
                            done.incrementAndGet()
                            doneAll.incrementAndGet()
                            consecutiveFailed.set(0)
                        } else {
                            failed.incrementAndGet()
                            failedAll.incrementAndGet()
                            // A failed attempt can leave a
                            // half-written file behind (osmdroid
                            // writes straight to the final path,
                            // no temp file), and loadTile trusts
                            // mere existence — without this delete
                            // the next resume would count the
                            // broken tile as done forever (v1.0.47 F2).
                            try {
                                managers[layerIndex].deleteTile(tileIndex)
                            } catch (_: Exception) {
                            }
                            if (consecutiveFailed.incrementAndGet() >=
                                CONSECUTIVE_FAILURE_LIMIT
                            ) {
                                abortPackage.set(true)
                            }
                        }
                        val now = System.currentTimeMillis()
                        if (now - lastNotify > 1000) {
                            lastNotify = now
                            val d = done.get()
                            setState(
                                prefs, id, OfflinePackageStatus.DOWNLOADING,
                                level.name, d, total,
                                d * OFFLINE_BYTES_PER_TILE, layers, regionJson
                            )
                            // Progress is work attempted, not
                            // tiles downloaded: failed tiles
                            // still count as done work, so the
                            // bar reaches 100% when the job
                            // ends instead of freezing at 98%.
                            updateNotification(
                                jobId, doneAll.get() + failedAll.get(), totalAll,
                                deleting = false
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
            attemptPool.shutdownNow()
            val d = done.get()
            val f = failed.get()
            // Any failed tile means the package is not fully
            // downloaded (v1.0.47 F1): the old code wrote
            // DOWNLOADED whenever at least one tile
            // succeeded, so the row showed a green check
            // while the bar sat below 100%. Cancelled and
            // aborted jobs keep their partial progress so
            // the next tap resumes from the tiles already
            // on disk.
            setState(
                prefs, id,
                offlineDownloadFinalStatus(cancelled.get(), abortPackage.get(), f),
                level.name, d, total, d * OFFLINE_BYTES_PER_TILE, layers, regionJson
            )
        }
        executor = null
        if (cancelled.get()) {
            showDoneNotification(jobId, cancelled = true)
        } else {
            showDoneNotification(
                jobId, cancelled = false,
                failed = failedAll.get(), downloaded = doneAll.get()
            )
        }
        stopForeground(false)
    }

    private fun runDelete(packageId: String) {
        val prefs = Prefs(this)
        val state = prefs.offlineStates().firstOrNull { it.id == packageId }
        val level = runCatching { OfflineLevel.valueOf(state?.level ?: "") }
            .getOrNull() ?: OfflineLevel.MEDIUM
        val layers = offlineLayersSet(state?.layers ?: "")
        // Delete exactly what was downloaded (v1.0.47 F3):
        // the row carries the region snapshot from download
        // time; only rows written before v1.0.47 have none,
        // and those fall back to the current region.
        val snapshotPoints = state?.region?.takeIf { it.isNotEmpty() }
            ?.let { offlineRegionPoints(it) }
        val tiles = offlineTileIndices(this, packageId, level, snapshotPoints)
        layers.forEach { layer ->
            val manager = offlineCacheManager(this, tileSourceForLayer(layer))
            tiles.forEach { index ->
                try {
                    manager.deleteTile(index)
                } catch (_: Exception) {
                }
            }
        }
        prefs.saveOfflineStates(
            prefs.offlineStates().map {
                if (it.id == packageId) {
                    it.copy(
                        status = OfflinePackageStatus.NOT_DOWNLOADED,
                        level = "", downloadedTiles = 0, totalTiles = 0,
                        downloadedBytes = 0, region = ""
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
        downloadedBytes: Long,
        layers: Set<String>,
        // Custom region snapshot (v1.0.47 F3). setState
        // rebuilds the whole row, so every call for a
        // custom package must carry it or the snapshot
        // is lost on the first progress tick.
        region: String = ""
    ) {
        val states = prefs.offlineStates().toMutableList()
        val index = states.indexOfFirst { it.id == id }
        val row = OfflinePackageState(
            id, status, level, downloadedTiles, totalTiles, downloadedBytes,
            offlineLayersString(layers), region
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

    private fun showDoneNotification(
        jobId: String,
        cancelled: Boolean,
        failed: Long = 0,
        downloaded: Long = 0
    ) {
        try {
            val manager = notificationChannel()
            val text = when {
                cancelled -> getString(R.string.offline_download_cancelled)
                // The network gate already passed: failing
                // every single tile means the tile server
                // did not answer at all — say that, not
                // "no network" (v1.0.9 F11).
                failed > 0 && downloaded == 0L ->
                    getString(R.string.offline_server_unreachable)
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
fun offlineCacheManager(
    context: Context,
    source: OnlineTileSourceBase
): CacheManager {
    Configuration.getInstance().load(
        context,
        context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE)
    )
    Configuration.getInstance().userAgentValue = "TXSpot/${BuildConfig.VERSION_NAME}"
    Configuration.getInstance().osmdroidBasePath = File(context.filesDir, "osmdroid")
    // Cache cap and trim line (v1.0.47 F4): osmdroid's
    // trim line defaults to 500 MB, so setting only the
    // 4 GB cap let a big download cross the cap and get
    // silently cut to 500 MB, oldest tiles first, while
    // the row still said DOWNLOADED. The biggest
    // downloadable content (HIGH, all continents, both
    // layers) is ~7.4 GB, so the cap sits well above it;
    // a truly full disk still fails tile by tile and
    // lands as FAILED, not a lie.
    Configuration.getInstance().tileFileSystemCacheMaxBytes = 16L * 1024 * 1024 * 1024
    Configuration.getInstance().tileFileSystemCacheTrimBytes = 15L * 1024 * 1024 * 1024
    return CacheManager(source, TileWriter(), 0, 19)
}

/** The tile source for one download layer (v1.0.9 F12). */
fun tileSourceForLayer(layer: String): OnlineTileSourceBase =
    if (layer == OFFLINE_LAYER_SATELLITE) EsriTileSource() else TileSourceFactory.MAPNIK

/**
 * Tile indices (MapTileIndex longs) for one package at one
 * level. Continents use CacheManager's own coverage; the
 * custom region enumerates tiles whose rectangle
 * intersects the polygon (v1.0.11 F1: the old centre-only
 * test returned zero tiles for any hand-drawn region
 * smaller than one tile).
 */
fun offlineTileIndices(
    context: Context,
    packageId: String,
    level: OfflineLevel,
    // The custom region read at download start (v1.0.47
    // F3): passing it in keeps the tiles and the row's
    // snapshot on the same region even if the user
    // redraws it mid-download. Null reads it fresh.
    customPoints: List<LocationPoint>? = null
): List<Long> =
    offlineTileIndicesForZoomRange(
        context, packageId, level.zoomMin, level.zoomMax, customPoints
    )

/**
 * Tile indices for one package over an explicit zoom
 * range (v1.0.63 F3): the same enumeration as
 * [offlineTileIndices], only the zoom window is given
 * directly — the re-download purge needs "the levels
 * above the new max zoom", which no OfflineLevel names.
 */
fun offlineTileIndicesForZoomRange(
    context: Context,
    packageId: String,
    zoomMin: Int,
    zoomMax: Int,
    customPoints: List<LocationPoint>? = null
): List<Long> {
    if (zoomMax < zoomMin) return emptyList()
    if (packageId == OFFLINE_PACKAGE_CUSTOM) {
        val points = customPoints ?: Prefs(context).offlineCustomRegion()
        if (points.size < 3) return emptyList()
        return offlinePolygonTileIndices(points, zoomMin, zoomMax)
    }
    val continent = OFFLINE_CONTINENTS.firstOrNull { it.id == packageId }
        ?: return emptyList()
    val bbox = BoundingBox(
        continent.bbox.latMax, continent.bbox.lonMax,
        continent.bbox.latMin, continent.bbox.lonMin
    )
    return CacheManager.getTilesCoverage(bbox, zoomMin, zoomMax)
}

/**
 * Tile indices whose rectangle intersects a hand-drawn
 * polygon — the same shared enumeration the size
 * estimate uses (OfflineMaps.kt), so estimate and
 * download can never disagree again.
 */
fun offlinePolygonTileIndices(
    points: List<LocationPoint>,
    zoomMin: Int,
    zoomMax: Int
): List<Long> =
    offlinePolygonTiles(points, zoomMin, zoomMax).map {
        MapTileIndex.getTileIndex(it.zoom, it.x, it.y)
    }
