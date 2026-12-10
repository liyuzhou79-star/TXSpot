package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkConfigTest {

    private val threePoints = listOf(
        LocationPoint(0.0, 0.0),
        LocationPoint(0.0, 0.01),
        LocationPoint(0.0, 0.02)
    )
    private val disguise = DisguiseSettings(
        moveMode = MOVE_SMOOTH, speedMps = 1.4, endMode = END_LOOP
    )

    @Test
    fun encodeDecode_roundTrip() {
        val config = newWalkConfig("上班路", KIND_MARKS, threePoints, disguise, 1000L)
        val decoded = decodeWalkConfigs(encodeWalkConfigs(listOf(config)))
        assertEquals(1, decoded.size)
        assertEquals("上班路", decoded[0].name)
        assertEquals(KIND_MARKS, decoded[0].kind)
        assertEquals(threePoints, decoded[0].points)
        assertEquals(END_LOOP, decoded[0].disguise.endMode)
        assertEquals(1000L, decoded[0].createdAt)
    }

    @Test
    fun badJson_isEmpty_badRowsSkipped() {
        assertTrue(decodeWalkConfigs("not json").isEmpty())
        assertTrue(decodeWalkConfigs("[{\"kind\":\"nope\",\"points\":[]}]").isEmpty())
        assertTrue(decodeWalkConfigs("[{\"kind\":\"route\",\"points\":[]}]").isEmpty())
    }

    @Test
    fun nonObjectRow_isSkipped_restSurvive() {
        // v1.0.48 F4: a stray value in the array used to throw
        // and wipe the whole walk-config list.
        val config = newWalkConfig("上班路", KIND_MARKS, threePoints, disguise, 1000L)
        val good = encodeWalkConfigs(listOf(config))
        val decoded = decodeWalkConfigs(good.dropLast(1) + ",42]")
        assertEquals(1, decoded.size)
        assertEquals("上班路", decoded[0].name)
    }

    @Test
    fun add_fullAt20_refuses() {
        val full = (1..20).map {
            newWalkConfig("W$it", KIND_ROUTE, threePoints, disguise, it.toLong())
        }
        assertNull(addWalkConfig(full, newWalkConfig("One more", KIND_ROUTE, threePoints, disguise, 99L)))
    }

    @Test
    fun routeDisguise_isSmoothNoJitterNoDwell() {
        val d = routeDisguise(4.0, END_PINGPONG)
        assertEquals(MOVE_SMOOTH, d.moveMode)
        assertFalse(d.jitterEnabled)
        assertEquals(0, d.dwellSeconds)
        assertEquals(4.0, d.speedMps, 0.001)
        assertEquals(END_PINGPONG, d.endMode)
        assertFalse(d.cornerArc)
    }

    @Test
    fun sameWalkPoints_orderMatters() {
        assertTrue(sameWalkPoints(threePoints, threePoints))
        assertFalse(sameWalkPoints(threePoints, threePoints.reversed()))
        assertFalse(sameWalkPoints(threePoints, threePoints.dropLast(1)))
    }

    @Test
    fun migrate_templatesAndRoutes_becomeWalkConfigs() {
        val template = newMarksTemplate("模板", threePoints, disguise, 1000L)
        val route = newSavedRoute("路线", threePoints, 2000L)
        val migrated = migrateWalkConfigs(listOf(template), listOf(route), 4.0, END_STOP, 3000L)
        assertEquals(2, migrated.size)
        assertEquals(KIND_MARKS, migrated[0].kind)
        assertEquals("模板", migrated[0].name)
        assertEquals(END_LOOP, migrated[0].disguise.endMode)
        assertEquals(KIND_ROUTE, migrated[1].kind)
        assertEquals("路线", migrated[1].name)
        assertEquals(4.0, migrated[1].disguise.speedMps, 0.001)
        assertEquals(END_STOP, migrated[1].disguise.endMode)
    }

    @Test
    fun renameAndRemove_onlyTouchThatId() {
        val a = newWalkConfig("a", KIND_ROUTE, threePoints, disguise, 1L)
        val b = newWalkConfig("b", KIND_ROUTE, threePoints, disguise, 2L)
        val renamed = renameWalkConfig(listOf(a, b), a.id, "A2")
        assertEquals("A2", renamed[0].name)
        assertEquals("b", renamed[1].name)
        assertEquals(listOf(b), removeWalkConfig(renamed, a.id))
        assertEquals(listOf(a, b), removeWalkConfig(listOf(a, b), "nope"))
    }

    @Test
    fun pin_sortsToFrontInPinOrder_unpinReturnsToOriginalSpot() {
        val a = newWalkConfig("a", KIND_ROUTE, threePoints, disguise, 1L)
        val b = newWalkConfig("b", KIND_ROUTE, threePoints, disguise, 2L)
        val c = newWalkConfig("c", KIND_ROUTE, threePoints, disguise, 3L)
        val list = listOf(a, b, c)
        assertEquals(listOf("a", "b", "c"), sortWalkConfigsByPin(list).map { it.name })
        val pinned = setWalkConfigPinned(list, c.id, true, 5_000L)
        assertEquals(listOf("c", "a", "b"), sortWalkConfigsByPin(pinned).map { it.name })
        val pinnedTwo = setWalkConfigPinned(pinned, a.id, true, 6_000L)
        assertEquals(listOf("c", "a", "b"), sortWalkConfigsByPin(pinnedTwo).map { it.name })
        val unpinned = setWalkConfigPinned(pinnedTwo, c.id, false, 7_000L)
        assertEquals(listOf("a", "b", "c"), sortWalkConfigsByPin(unpinned).map { it.name })
    }

    @Test
    fun markUsed_onlyTouchesThatId_setsLastUsedAt() {
        // v1.0.60 F1: "last used" is written only when the
        // walk really starts — the pure half of that fix.
        val a = newWalkConfig("a", KIND_ROUTE, threePoints, disguise, 1L)
        val b = newWalkConfig("b", KIND_ROUTE, threePoints, disguise, 2L)
        val marked = markWalkConfigUsed(listOf(a, b), a.id, 9_000L)
        assertEquals(9_000L, marked[0].lastUsedAt)
        assertEquals("a", marked[0].name)
        assertNull(marked[1].lastUsedAt)
        assertEquals("b", marked[1].name)
    }

    @Test
    fun markUsed_unknownId_returnsListUnchanged() {
        val a = newWalkConfig("a", KIND_ROUTE, threePoints, disguise, 1L)
        val marked = markWalkConfigUsed(listOf(a), "nope", 9_000L)
        assertEquals(listOf(a), marked)
    }

    @Test
    fun markUsed_refreshesLastUsedAt_keepsOtherFields() {
        val a = newWalkConfig("a", KIND_ROUTE, threePoints, disguise, 1L)
            .copy(lastUsedAt = 5_000L, pinned = true, pinnedAtMillis = 6_000L)
        val marked = markWalkConfigUsed(listOf(a), a.id, 9_000L)
        assertEquals(9_000L, marked[0].lastUsedAt)
        assertTrue(marked[0].pinned)
        assertEquals(6_000L, marked[0].pinnedAtMillis)
        assertEquals(1L, marked[0].createdAt)
    }

    @Test
    fun markUsedForWalk_matchesKindAndPoints_marksIt() {
        // v1.0.88 F1: a walk loaded from favorites and
        // started from its page carries no config id, so
        // the start matches the config by kind + points.
        val a = newWalkConfig("a", KIND_ROUTE, threePoints, disguise, 1L)
        val b = newWalkConfig("b", KIND_MARKS, threePoints, disguise, 2L)
        val marked = markWalkConfigUsedForWalk(
            listOf(a, b), KIND_ROUTE, threePoints, 9_000L
        )
        assertEquals(9_000L, marked[0].lastUsedAt)
        assertNull(marked[1].lastUsedAt)
    }

    @Test
    fun markUsedForWalk_editedDraft_matchesNothing() {
        // The same points in the other kind, or one point
        // changed after loading, must not mark anything:
        // the walk that ran is not the saved one.
        val a = newWalkConfig("a", KIND_ROUTE, threePoints, disguise, 1L)
        val wrongKind = markWalkConfigUsedForWalk(
            listOf(a), KIND_MARKS, threePoints, 9_000L
        )
        assertEquals(listOf(a), wrongKind)
        val edited = threePoints.dropLast(1) +
            LocationPoint(0.0, 0.03)
        val changed = markWalkConfigUsedForWalk(
            listOf(a), KIND_ROUTE, edited, 9_000L
        )
        assertEquals(listOf(a), changed)
        assertEquals(emptyList<WalkConfig>(), markWalkConfigUsedForWalk(
            emptyList(), KIND_ROUTE, threePoints, 9_000L
        ))
    }

    @Test
    fun pin_roundTripKeepsPin_oldRowsDefaultUnpinned() {
        val config = newWalkConfig("上班路", KIND_MARKS, threePoints, disguise, 1000L)
            .copy(pinned = true, pinnedAtMillis = 2_000L)
        val decoded = decodeWalkConfigs(encodeWalkConfigs(listOf(config)))
        assertEquals(1, decoded.size)
        assertTrue(decoded[0].pinned)
        assertEquals(2_000L, decoded[0].pinnedAtMillis)
        val old = decodeWalkConfigs(
            "[{\"id\":\"x\",\"name\":\"旧\",\"kind\":\"route\",\"points\":[{\"lat\":0.0,\"lon\":0.0}],\"createdAt\":1000}]"
        )
        assertEquals(1, old.size)
        assertFalse(old[0].pinned)
    }

    @Test
    fun nameForWalk_matchByKindAndPoints_returnsName() {
        val route = newWalkConfig("上班路", KIND_ROUTE, threePoints, disguise, 1L)
        val marks = newWalkConfig("遛弯", KIND_MARKS, threePoints, disguise, 2L)
        val configs = listOf(route, marks)
        assertEquals(
            "上班路",
            walkConfigNameForWalk(configs, KIND_ROUTE, threePoints)
        )
        assertEquals(
            "遛弯",
            walkConfigNameForWalk(configs, KIND_MARKS, threePoints)
        )
    }

    @Test
    fun nameForWalk_noMatch_returnsNull() {
        val route = newWalkConfig("上班路", KIND_ROUTE, threePoints, disguise, 1L)
        // Same points, wrong kind: a marks draft must not
        // borrow the route config's name.
        assertNull(walkConfigNameForWalk(listOf(route), KIND_MARKS, threePoints))
        // Edited after loading: the draft is no longer the
        // saved walk, so it keeps the coordinate name.
        val edited = threePoints.dropLast(1) + LocationPoint(0.0, 0.03)
        assertNull(walkConfigNameForWalk(listOf(route), KIND_ROUTE, edited))
        assertNull(walkConfigNameForWalk(emptyList(), KIND_ROUTE, threePoints))
    }

    @Test
    fun migration_runsOnEmptyTableWhenNeverRun() {
        assertTrue(
            shouldRunWalkConfigMigration(migrated = false, existing = emptyList())
        )
    }

    @Test
    fun migration_skippedWhenTableAlreadyHasConfigs() {
        // A backup import can fill the table while the flag
        // is still false; running the migration then would
        // wipe the imported configs (v1.0.69 F1).
        val imported = listOf(
            newWalkConfig("上班路", KIND_MARKS, threePoints, disguise, 1000L)
        )
        assertFalse(
            shouldRunWalkConfigMigration(migrated = false, existing = imported)
        )
    }

    @Test
    fun migration_neverRunsTwice() {
        assertFalse(
            shouldRunWalkConfigMigration(migrated = true, existing = emptyList())
        )
    }
}
