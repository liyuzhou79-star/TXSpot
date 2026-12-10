package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

class BackupTest {

    private val point = LocationPoint(39.9042, 116.4074)
    private val place = SavedPlace("id-a", "家", 39.9042, 116.4074, 1000L, null)
    private val timer = newMockTimer(
        "早上", point, TIMER_ACTION_START, 8, 30, true, 1000L
    )

    private fun sampleData() = BackupData(
        favorites = listOf(place),
        history = listOf(place),
        timers = listOf(timer),
        draftRoute = listOf(point, LocationPoint(31.2304, 121.4737)),
        settings = BackupSettings(language = "en"),
        lastPoint = point,
        lastZoom = 15.0,
        exportedAt = 1234L
    )

    @Test
    fun json_roundTrip_keepsSections() {
        val back = parseBackupJson(buildBackupJson(sampleData()))
        assertTrue(back != null)
        assertEquals(listOf(place), back!!.favorites)
        assertEquals(listOf(timer), back.timers)
        assertEquals(2, back.draftRoute.size)
        assertEquals("en", back.settings.language)
        assertEquals(point, back.lastPoint)
        assertEquals(15.0, back.lastZoom, 0.001)
        assertEquals(1234L, back.exportedAt)
    }

    @Test
    fun json_roundTrip_keepsDraftRouteSpeedAndEndMode() {
        val data = sampleData().copy(
            draftRouteSpeedMps = 4.0,
            draftRouteEndMode = END_PINGPONG
        )
        val back = parseBackupJson(buildBackupJson(data))
        assertTrue(back != null)
        assertEquals(4.0, back!!.draftRouteSpeedMps, 0.001)
        assertEquals(END_PINGPONG, back.draftRouteEndMode)
    }

    @Test
    fun parse_oldBackupWithoutDraftFields_defaults() {
        // A v1.0.4 backup has no draft speed / end mode keys.
        val old = "{\"format\":\"txspot-backup\",\"version\":1," +
            "\"draftRoute\":[{\"lat\":39.9,\"lon\":116.4}]}"
        val back = parseBackupJson(old)
        assertTrue(back != null)
        assertEquals(SPEED_WALK_MPS, back!!.draftRouteSpeedMps, 0.001)
        assertEquals(END_STOP, back.draftRouteEndMode)
        // Illegal values fall back to the same defaults.
        val bad = "{\"format\":\"txspot-backup\",\"version\":1," +
            "\"draftRouteSpeedMps\":999.0,\"draftRouteEndMode\":\"nope\"}"
        val backBad = parseBackupJson(bad)
        assertTrue(backBad != null)
        assertEquals(SPEED_WALK_MPS, backBad!!.draftRouteSpeedMps, 0.001)
        assertEquals(END_STOP, backBad.draftRouteEndMode)
    }

    @Test
    fun json_roundTrip_keepsOfflineStates() {
        // v1.0.63 F1: the rows travel with the tiles.
        val states = listOf(
            OfflinePackageState(
                "asia", OfflinePackageStatus.DOWNLOADED, "HIGH", 100, 100,
                500L * 1024 * 1024, "standard,satellite", "[{\"lat\":30.0,\"lon\":120.0}]"
            ),
            OfflinePackageState(
                "europe", OfflinePackageStatus.FAILED, "MEDIUM", 40, 100,
                60L * 1024 * 1024, "standard"
            )
        )
        val back = parseBackupJson(buildBackupJson(sampleData().copy(offlineStates = states)))
        assertTrue(back != null)
        assertEquals(states, back!!.offlineStates)
    }

    @Test
    fun parse_oldBackupWithoutOfflineStates_defaultsEmpty() {
        // A pre-v1.0.63 backup has no offlineStates key.
        val old = "{\"format\":\"txspot-backup\",\"version\":1," +
            "\"favorites\":[]}"
        val back = parseBackupJson(old)
        assertTrue(back != null)
        assertEquals(emptyList<OfflinePackageState>(), back!!.offlineStates)
    }

    @Test
    fun merge_carriesIncomingOfflineStates() {
        // v1.0.63 F1: the rows follow the tiles, not the
        // overwrite choice — incoming wins, even empty.
        val existing = sampleData().copy(
            offlineStates = listOf(
                OfflinePackageState(
                    "europe", OfflinePackageStatus.DOWNLOADED, "MEDIUM", 10, 10, 30
                )
            )
        )
        val incoming = sampleData().copy(
            offlineStates = listOf(
                OfflinePackageState(
                    "asia", OfflinePackageStatus.DOWNLOADED, "HIGH", 20, 20, 40
                )
            )
        )
        val (merged, _) = mergeBackup(existing, incoming, true)
        assertEquals(incoming.offlineStates, merged.offlineStates)
        val (mergedEmpty, _) = mergeBackup(existing, sampleData(), false)
        assertEquals(emptyList<OfflinePackageState>(), mergedEmpty.offlineStates)
    }

    @Test
    fun json_roundTrip_keepsOfflineCustomRegion() {
        // v1.0.70 F1: the hand-drawn region travels with
        // the backup, or the imported custom pack hides.
        val region = listOf(
            LocationPoint(39.9, 116.4),
            LocationPoint(39.8, 116.5),
            LocationPoint(39.85, 116.3)
        )
        val back = parseBackupJson(
            buildBackupJson(sampleData().copy(offlineCustomRegion = region))
        )
        assertTrue(back != null)
        assertEquals(region, back!!.offlineCustomRegion)
    }

    @Test
    fun parse_oldBackupWithoutOfflineCustomRegion_defaultsEmpty() {
        // A pre-v1.0.70 backup has no offlineCustomRegion key.
        val old = "{\"format\":\"txspot-backup\",\"version\":1," +
            "\"favorites\":[]}"
        val back = parseBackupJson(old)
        assertTrue(back != null)
        assertEquals(emptyList<LocationPoint>(), back!!.offlineCustomRegion)
    }

    @Test
    fun merge_offlineCustomRegion_emptyIncomingKeepsExisting() {
        // v1.0.70 F1: an empty incoming region — an old
        // backup, or a phone that never drew one — must
        // not wipe the region already on this phone.
        val region = listOf(
            LocationPoint(39.9, 116.4),
            LocationPoint(39.8, 116.5),
            LocationPoint(39.85, 116.3)
        )
        val existing = sampleData().copy(offlineCustomRegion = region)
        val (kept, _) = mergeBackup(existing, sampleData(), true)
        assertEquals(region, kept.offlineCustomRegion)
        val other = listOf(
            LocationPoint(31.2, 121.4),
            LocationPoint(31.1, 121.5),
            LocationPoint(31.15, 121.3)
        )
        val (taken, _) = mergeBackup(
            existing, sampleData().copy(offlineCustomRegion = other), false
        )
        assertEquals(other, taken.offlineCustomRegion)
    }

    @Test
    fun parse_rejectsWrongFormatAndVersion() {
        assertNull(parseBackupJson("{\"format\":\"other\",\"version\":1}"))
        assertNull(parseBackupJson("{\"format\":\"txspot-backup\",\"version\":2}"))
        assertNull(parseBackupJson("not json"))
        assertNull(parseBackupJson(""))
    }

    @Test
    fun conflicts_sameNameCounts_differentNameDoesNot() {
        val existing = sampleData()
        val incoming = sampleData().copy(
            favorites = listOf(place.copy(id = "id-b", name = "家")),
            timers = listOf(timer.copy(id = "t2", name = "晚上"))
        )
        val conflicts = findConflicts(existing, incoming)
        assertEquals(1, conflicts.size)
        assertEquals("favorite", conflicts[0].kind)
        assertEquals("家", conflicts[0].name)
    }

    @Test
    fun merge_overwrite_replaces_skipKeeps() {
        val existing = sampleData()
        val incoming = sampleData().copy(
            favorites = listOf(place.copy(id = "id-b", name = "家", latitude = 1.0)),
            timers = listOf(timer.copy(id = "t2", name = "早上", hour = 9))
        )
        val (overwritten, countsOver) = mergeBackup(existing, incoming, true)
        assertEquals(1.0, overwritten.favorites[0].latitude, 0.001)
        assertEquals(9, overwritten.timers[0].hour)
        assertEquals(1, countsOver.favorites)
        val (skipped, countsSkip) = mergeBackup(existing, incoming, false)
        assertEquals(39.9042, skipped.favorites[0].latitude, 0.001)
        assertEquals(8, skipped.timers[0].hour)
        assertEquals(0, countsSkip.favorites)
    }

    @Test
    fun merge_samePlaceDifferentName_overwriteRenames_skipKeeps() {
        // v1.0.48 F3: the same place under a new name in the
        // backup used to be silently dropped even on overwrite.
        val existing = sampleData()
        val incoming = sampleData().copy(
            favorites = listOf(place.copy(id = "id-b", name = "公司"))
        )
        val (overwritten, countsOver) = mergeBackup(existing, incoming, true)
        assertEquals(1, overwritten.favorites.size)
        assertEquals("公司", overwritten.favorites[0].name)
        assertEquals(1, countsOver.favorites)
        val (skipped, countsSkip) = mergeBackup(existing, incoming, false)
        assertEquals(1, skipped.favorites.size)
        assertEquals("家", skipped.favorites[0].name)
        assertEquals(0, countsSkip.favorites)
    }

    @Test
    fun merge_walkConfigSamePointsDifferentName_noDuplicate() {
        // v1.0.99 F1: the same walk under a different name is
        // still the same walk — importing it must not leave
        // two identical rows, or the start paths (which match
        // by kind + points) would mark and name the first one.
        val points = listOf(point, LocationPoint(31.2304, 121.4737))
        val disguise = routeDisguise(SPEED_WALK_MPS, END_STOP)
        val existing = sampleData().copy(
            walkConfigs = listOf(
                newWalkConfig("公司路线", KIND_ROUTE, points, disguise, 1000L)
            )
        )
        val incoming = sampleData().copy(
            walkConfigs = listOf(
                newWalkConfig("上班路", KIND_ROUTE, points, disguise, 2000L)
            )
        )
        val (overwritten, countsOver) = mergeBackup(existing, incoming, true)
        assertEquals(1, overwritten.walkConfigs.size)
        assertEquals("上班路", overwritten.walkConfigs[0].name)
        assertEquals(1, countsOver.walkConfigs)
        val (skipped, countsSkip) = mergeBackup(existing, incoming, false)
        assertEquals(1, skipped.walkConfigs.size)
        assertEquals("公司路线", skipped.walkConfigs[0].name)
        assertEquals(0, countsSkip.walkConfigs)
    }

    @Test
    fun merge_walkConfigSamePointsDifferentKind_bothKept() {
        // Kind is part of the identity: a route walk and a
        // marks walk over the same points are two walks.
        val points = listOf(point, LocationPoint(31.2304, 121.4737))
        val disguise = routeDisguise(SPEED_WALK_MPS, END_STOP)
        val existing = sampleData().copy(
            walkConfigs = listOf(
                newWalkConfig("上班路", KIND_ROUTE, points, disguise, 1000L)
            )
        )
        val incoming = sampleData().copy(
            walkConfigs = listOf(
                newWalkConfig("上班标点", KIND_MARKS, points, disguise, 2000L)
            )
        )
        val (merged, counts) = mergeBackup(existing, incoming, true)
        assertEquals(2, merged.walkConfigs.size)
        assertEquals(1, counts.walkConfigs)
    }

    @Test
    fun merge_walkConfigSameNameDifferentPoints_nameRuleStillApplies() {
        // Same name, different points: the old name rule —
        // overwrite replaces, keep skips — still applies.
        val pointsA = listOf(point, LocationPoint(31.2304, 121.4737))
        val pointsB = listOf(point, LocationPoint(22.5431, 114.0577))
        val disguise = routeDisguise(SPEED_WALK_MPS, END_STOP)
        val existing = sampleData().copy(
            walkConfigs = listOf(
                newWalkConfig("上班路", KIND_ROUTE, pointsA, disguise, 1000L)
            )
        )
        val incoming = sampleData().copy(
            walkConfigs = listOf(
                newWalkConfig("上班路", KIND_ROUTE, pointsB, disguise, 2000L)
            )
        )
        val (overwritten, _) = mergeBackup(existing, incoming, true)
        assertEquals(1, overwritten.walkConfigs.size)
        assertEquals(pointsB, overwritten.walkConfigs[0].points)
        val (skipped, countsSkip) = mergeBackup(existing, incoming, false)
        assertEquals(1, skipped.walkConfigs.size)
        assertEquals(pointsA, skipped.walkConfigs[0].points)
        assertEquals(0, countsSkip.walkConfigs)
    }

    @Test
    fun merge_history_deduplicatesByPlace() {
        val existing = sampleData()
        val incoming = sampleData().copy(
            history = listOf(place.copy(id = "id-c", name = "另一个名字"))
        )
        val (merged, counts) = mergeBackup(existing, incoming, true)
        assertEquals(1, merged.history.size)
        assertEquals(0, counts.history)
    }

    @Test
    fun merge_history_cap_dropsOldIncoming_notCounted() {
        // v1.1.20 F1: the import toast counts merged rows,
        // so only incoming rows that actually landed may
        // count — an incoming row older than the 20 rows
        // already on the phone is added by the loop and
        // then dropped by the cap, and must not be claimed.
        val existingHistory = (0 until 20).map { i ->
            SavedPlace(
                "hist-$i", "旧$i", 30.0 + i * 0.01, 120.0,
                1000L + i, 2000L + i * 1000L
            )
        }
        val incomingRow = SavedPlace("hist-in", "更旧", 39.9, 116.4, 500L, 1000L)
        val existing = sampleData().copy(history = existingHistory)
        val incoming = sampleData().copy(history = listOf(incomingRow))
        val (merged, counts) = mergeBackup(existing, incoming, true)
        assertEquals(20, merged.history.size)
        assertTrue(merged.history.none { it.id == "hist-in" })
        assertEquals(0, counts.history)
    }

    @Test
    fun merge_history_newIncoming_survivesCap_counted() {
        // The flip side of v1.1.20 F1: an incoming row
        // newer than the rows on the phone survives the
        // cap and still counts as imported.
        val existingHistory = (0 until 20).map { i ->
            SavedPlace(
                "hist-$i", "旧$i", 30.0 + i * 0.01, 120.0,
                1000L + i, 2000L + i * 1000L
            )
        }
        val incomingRow = SavedPlace("hist-in", "最新", 39.9, 116.4, 500L, 99999L)
        val existing = sampleData().copy(history = existingHistory)
        val incoming = sampleData().copy(history = listOf(incomingRow))
        val (merged, counts) = mergeBackup(existing, incoming, true)
        assertEquals(20, merged.history.size)
        assertTrue(merged.history.any { it.id == "hist-in" })
        assertEquals(1, counts.history)
    }

    @Test
    fun formatBackupSize_buckets() {
        assertEquals("0 B", formatBackupSize(0))
        assertEquals("512 B", formatBackupSize(512))
        assertEquals("2 KB", formatBackupSize(2048))
        assertEquals("1.5 MB", formatBackupSize(1_572_864))
    }

    @Test
    fun zip_roundTrip_jsonOnlyAndWithTiles() {
        val json = buildBackupJson(sampleData())
        val bytes = ByteArrayOutputStream().also { writeBackupZip(it, json, null) }.toByteArray()
        assertEquals(json, readBackupZip(ByteArrayInputStream(bytes), null))

        val cacheDir = File.createTempFile("cache", "").let {
            it.delete()
            it.mkdir()
            it
        }
        File(cacheDir, "tiles").mkdir()
        File(cacheDir, "tiles/1.txt").writeText("tile")
        val bytes2 = ByteArrayOutputStream().also { writeBackupZip(it, json, cacheDir) }.toByteArray()
        val outDir = File.createTempFile("out", "").let {
            it.delete()
            it.mkdir()
            it
        }
        assertEquals(json, readBackupZip(ByteArrayInputStream(bytes2), outDir))
        assertEquals("tile", File(outDir, "tiles/1.txt").readText())
        cacheDir.deleteRecursively()
        outDir.deleteRecursively()
    }

    @Test
    fun zip_badInput_returnsNull() {
        assertNull(readBackupZip(ByteArrayInputStream("not a zip".toByteArray()), null))
    }

    @Test
    fun zip_siblingDirEntry_isRejected() {
        // v1.0.15 F4: the old prefix check had no trailing
        // separator, so an entry escaping to a sibling dir
        // whose name merely starts with the target dir's
        // name slipped through and wrote outside the cache.
        val json = buildBackupJson(sampleData())
        val outDir = File.createTempFile("out", "").let {
            it.delete()
            it.mkdir()
            it
        }
        val evilDir = File(outDir.parentFile, outDir.name + "-evil")
        val bytes = ByteArrayOutputStream().also { out ->
            java.util.zip.ZipOutputStream(out).use { zip ->
                zip.putNextEntry(java.util.zip.ZipEntry(BACKUP_JSON_NAME))
                zip.write(json.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                zip.putNextEntry(java.util.zip.ZipEntry("tiles/../${outDir.name}-evil/x.txt"))
                zip.write("evil".toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                zip.putNextEntry(java.util.zip.ZipEntry("tiles/good.txt"))
                zip.write("good".toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }.toByteArray()
        assertEquals(json, readBackupZip(ByteArrayInputStream(bytes), outDir))
        assertTrue(!evilDir.exists())
        assertEquals("good", File(outDir, "good.txt").readText())
        outDir.deleteRecursively()
        evilDir.deleteRecursively()
    }

    @Test
    fun parse_lastZoom_outOfRange_defaults_validKept() {
        // v1.0.15 F4: a wild zoom from a crafted backup
        // used to land straight in prefs.
        val badLow = "{\"format\":\"txspot-backup\",\"version\":1,\"lastZoom\":-5.0}"
        val badHigh = "{\"format\":\"txspot-backup\",\"version\":1,\"lastZoom\":9999.0}"
        val good = "{\"format\":\"txspot-backup\",\"version\":1,\"lastZoom\":15.5}"
        assertEquals(12.0, parseBackupJson(badLow)!!.lastZoom, 0.001)
        assertEquals(12.0, parseBackupJson(badHigh)!!.lastZoom, 0.001)
        assertEquals(15.5, parseBackupJson(good)!!.lastZoom, 0.001)
    }

    @Test
    fun encodeDecodeBackupConflicts_roundTrip() {
        // v1.0.37 F1: the import conflict dialog survives
        // a rotation, conflicts and all.
        val conflicts = listOf(
            BackupConflict("favorite", "家"),
            BackupConflict("timer", "上班")
        )
        val decoded = decodeBackupConflicts(encodeBackupConflicts(conflicts))
        assertEquals(conflicts, decoded)
        assertEquals(emptyList<BackupConflict>(), decodeBackupConflicts("[]"))
        assertEquals(emptyList<BackupConflict>(), decodeBackupConflicts("not json"))
    }

    @Test
    fun decodeBackupConflicts_brokenRows_skipped() {
        val decoded = decodeBackupConflicts(
            "[{\"kind\":\"favorite\",\"name\":\"家\"}," +
                "{\"kind\":\"\",\"name\":\"x\"}," +
                "{\"kind\":\"timer\"}," +
                "42]"
        )
        assertEquals(listOf(BackupConflict("favorite", "家")), decoded)
    }
}
