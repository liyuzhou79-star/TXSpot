package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedPlaceTest {

    private fun place(name: String, lat: Double, lon: Double) =
        SavedPlace("id-$name", name, lat, lon, 1_000L, null)

    @Test
    fun `encode and decode round-trip keeps every field`() {
        val original = SavedPlace("abc", "家", 39.9042, 116.4074, 1_700_000_000_000L, 1_700_000_100_000L)
        val decoded = decodeSavedPlaces(encodeSavedPlaces(listOf(original)))
        assertEquals(listOf(original), decoded)
    }

    @Test
    fun `damaged json decodes to an empty list`() {
        assertEquals(emptyList<SavedPlace>(), decodeSavedPlaces("not json at all"))
        assertEquals(emptyList<SavedPlace>(), decodeSavedPlaces(""))
        assertEquals(emptyList<SavedPlace>(), decodeSavedPlaces("[{\"lat\":999,\"lon\":0}]"))
    }

    @Test
    fun `history caps at 20 and drops the oldest`() {
        var history = emptyList<SavedPlace>()
        for (i in 0 until 25) {
            history = recordHistory(history, place("p$i", i.toDouble(), 0.0), 2_000L + i)
        }
        assertEquals(20, history.size)
        assertEquals("p24", history.first().name)
        assertEquals("p5", history.last().name)
    }

    @Test
    fun `reusing the same point keeps one entry, refreshes the time and takes the new name`() {
        // v1.0.48 F1: a favorite renamed from "家" to "公司"
        // must not keep showing the old name in history.
        val first = recordHistory(emptyList(), place("家", 39.9042, 116.4074), 2_000L)
        val second = recordHistory(first, place("公司", 39.9042, 116.4074), 9_000L)
        assertEquals(1, second.size)
        assertEquals(9_000L, second.first().lastUsedAt)
        assertEquals("id-家", second.first().id)
        assertEquals("公司", second.first().name)
    }

    @Test
    fun `reusing the same point with a coordinate label keeps the old name`() {
        // v1.0.48 F1: starting from a bare map pin builds a
        // "lat, lon" fallback name — it must not clobber a
        // good name already in history.
        val first = recordHistory(emptyList(), place("家", 39.9042, 116.4074), 2_000L)
        val second = recordHistory(
            first, place("39.904200, 116.407400", 39.9042, 116.4074), 9_000L
        )
        assertEquals(1, second.size)
        assertEquals(9_000L, second.first().lastUsedAt)
        assertEquals("家", second.first().name)
    }

    @Test
    fun `coordinate label detection`() {
        assertTrue(isCoordinateLabel("39.904200, 116.407400"))
        assertTrue(isCoordinateLabel("39.9042,116.4074"))
        assertTrue(isCoordinateLabel("-90.0, -180.0"))
        assertFalse(isCoordinateLabel("家"))
        assertFalse(isCoordinateLabel("39.9042"))
        assertFalse(isCoordinateLabel("91.0, 116.4"))
        assertFalse(isCoordinateLabel("39.9042, 181.0"))
        assertFalse(isCoordinateLabel("abc, def"))
        assertFalse(isCoordinateLabel("39.9042, 116.4074, 1.0"))
    }

    @Test
    fun `a non-object row is skipped, the good rows survive`() {
        // v1.0.48 F4: one stray value in the array used to
        // throw and wipe the whole favorites/history list.
        val decoded = decodeSavedPlaces(
            "[{\"id\":\"a\",\"name\":\"家\",\"lat\":1.0,\"lon\":2.0,\"createdAt\":1000}," +
                "42," +
                "{\"id\":\"b\",\"name\":\"公司\",\"lat\":3.0,\"lon\":4.0,\"createdAt\":2000}]"
        )
        assertEquals(listOf("a", "b"), decoded.map { it.id })
    }

    @Test
    fun `favorites refuse a 51st entry`() {
        var favorites = emptyList<SavedPlace>()
        for (i in 0 until 50) {
            favorites = addFavorite(favorites, place("p$i", i.toDouble(), 0.0))!!
        }
        assertNull(addFavorite(favorites, place("p50", 50.0, 0.0)))
        assertEquals(50, favorites.size)
    }

    @Test
    fun `adding the same point twice keeps one favorite`() {
        val once = addFavorite(emptyList(), place("家", 39.9042, 116.4074))!!
        val twice = addFavorite(once, place("家", 39.9042, 116.4074))!!
        assertEquals(1, twice.size)
    }

    @Test
    fun `rename and remove only touch the named favorite`() {
        val list = listOf(place("a", 1.0, 1.0), place("b", 2.0, 2.0))
        val renamed = renameFavorite(list, "id-a", "新名字")
        assertEquals("新名字", renamed[0].name)
        assertEquals("b", renamed[1].name)
        assertEquals(listOf("id-b"), removeFavorite(renamed, "id-a").map { it.id })
    }

    @Test
    fun `renaming a favorite renames the history row at the same place`() {
        val history = listOf(
            place("家", 39.9042, 116.4074),
            place("公司", 31.2304, 121.4737)
        )
        val renamed = renameHistoryPlace(
            history, LocationPoint(39.9042, 116.4074), "新家"
        )
        assertEquals("新家", renamed[0].name)
        assertEquals("公司", renamed[1].name)
        // The row keeps its id and time: only the name moves.
        assertEquals("id-家", renamed[0].id)
    }

    @Test
    fun `renaming a favorite with no history row changes nothing`() {
        val history = listOf(place("公司", 31.2304, 121.4737))
        val renamed = renameHistoryPlace(
            history, LocationPoint(39.9042, 116.4074), "新家"
        )
        assertEquals(listOf("公司"), renamed.map { it.name })
    }

    @Test
    fun `renaming a favorite replaces a coordinate label in history`() {
        val history = listOf(place("39.904200, 116.407400", 39.9042, 116.4074))
        val renamed = renameHistoryPlace(
            history, LocationPoint(39.9042, 116.4074), "家"
        )
        assertEquals("家", renamed[0].name)
    }

    @Test
    fun `renaming a walk renames the history row it left at its first stop`() {
        // v1.0.88 F2: starting a walk records its first
        // stop under the walk's name, so a renamed walk
        // must take its history row along — the same gap
        // v1.0.79 F1 closed for favorite points.
        val history = listOf(
            place("上班路", 39.9042, 116.4074),
            place("上班路", 31.2304, 121.4737)
        )
        val renamed = renameHistoryWalk(
            history, LocationPoint(39.9042, 116.4074), "上班路", "公司路线"
        )
        assertEquals("公司路线", renamed[0].name)
        // Same name at another point is another walk's row.
        assertEquals("上班路", renamed[1].name)
        assertEquals("id-上班路", renamed[0].id)
    }

    @Test
    fun `renaming a walk leaves a favorite's row at the same point alone`() {
        // The row at the first stop may belong to a
        // favorite point, not the walk: its name is the
        // user's word for the point, so only a row still
        // carrying the walk's old name follows the rename.
        val history = listOf(place("家", 39.9042, 116.4074))
        val renamed = renameHistoryWalk(
            history, LocationPoint(39.9042, 116.4074), "上班路", "公司路线"
        )
        assertEquals(listOf("家"), renamed.map { it.name })
        assertEquals(emptyList<SavedPlace>(), renameHistoryWalk(
            emptyList(), LocationPoint(39.9042, 116.4074), "上班路", "公司路线"
        ))
    }

    @Test
    fun `pin sorts to the front in pin order, unpin returns to the original spot`() {
        val list = listOf(place("a", 1.0, 1.0), place("b", 2.0, 2.0), place("c", 3.0, 3.0))
        assertEquals(listOf("a", "b", "c"), sortFavoritesByPin(list).map { it.name })
        val pinned = setFavoritePinned(list, "id-c", true, 5_000L)
        assertEquals(listOf("c", "a", "b"), sortFavoritesByPin(pinned).map { it.name })
        val pinnedTwo = setFavoritePinned(pinned, "id-a", true, 6_000L)
        // Earliest pin on top: c (5_000) before a (6_000).
        assertEquals(listOf("c", "a", "b"), sortFavoritesByPin(pinnedTwo).map { it.name })
        val unpinned = setFavoritePinned(pinnedTwo, "id-c", false, 7_000L)
        assertEquals(listOf("a", "b", "c"), sortFavoritesByPin(unpinned).map { it.name })
        assertEquals(0L, unpinned.first { it.id == "id-c" }.pinnedAtMillis)
    }

    @Test
    fun `encode and decode round-trip keeps the pin`() {
        val original = SavedPlace(
            "abc", "家", 39.9042, 116.4074, 1_700_000_000_000L, null,
            pinned = true, pinnedAtMillis = 1_700_000_200_000L
        )
        val decoded = decodeSavedPlaces(encodeSavedPlaces(listOf(original)))
        assertEquals(listOf(original), decoded)
        // Rows written before v1.0.9 have no pin keys.
        val old = decodeSavedPlaces(
            "[{\"id\":\"x\",\"name\":\"旧\",\"lat\":1.0,\"lon\":2.0,\"createdAt\":1000}]"
        )
        assertEquals(1, old.size)
        assertFalse(old[0].pinned)
        assertEquals(0L, old[0].pinnedAtMillis)
    }

    @Test
    fun `relative time buckets minutes hours days`() {
        assertEquals(Pair(0L, 0), relativeTimeParts(1_000L, 1_030L))
        assertEquals(Pair(5L, 1), relativeTimeParts(0L, 5 * 60_000L))
        assertEquals(Pair(3L, 2), relativeTimeParts(0L, 3 * 3_600_000L))
        assertEquals(Pair(2L, 3), relativeTimeParts(0L, 2 * 86_400_000L))
    }
}
