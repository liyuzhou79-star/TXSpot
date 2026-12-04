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
    fun `reusing the same point keeps one entry and refreshes the time`() {
        val first = recordHistory(emptyList(), place("家", 39.9042, 116.4074), 2_000L)
        val second = recordHistory(first, place("公司", 39.9042, 116.4074), 9_000L)
        assertEquals(1, second.size)
        assertEquals(9_000L, second.first().lastUsedAt)
        assertEquals("id-家", second.first().id)
        assertEquals("家", second.first().name)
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
    fun `relative time buckets minutes hours days`() {
        assertEquals(Pair(0L, 0), relativeTimeParts(1_000L, 1_030L))
        assertEquals(Pair(5L, 1), relativeTimeParts(0L, 5 * 60_000L))
        assertEquals(Pair(3L, 2), relativeTimeParts(0L, 3 * 3_600_000L))
        assertEquals(Pair(2L, 3), relativeTimeParts(0L, 2 * 86_400_000L))
    }

    @Test
    fun frequent_fullAt12_refuses() {
        val full = (1..MAX_FREQUENT_PLACES).map { place("p$it", it * 0.001, 0.0) }
        assertNull(addFrequentPlace(full, place("one more", 9.0, 9.0)))
        val almost = full.dropLast(1)
        assertEquals(MAX_FREQUENT_PLACES, addFrequentPlace(almost, place("last", 9.0, 9.0))!!.size)
    }

    @Test
    fun frequent_samePlace_countsAsDuplicate() {
        val one = addFrequentPlace(emptyList(), place("a", 39.9042, 116.4074))!!
        assertTrue(isFrequentPlace(one, LocationPoint(39.9042, 116.4074)))
        assertFalse(isFrequentPlace(one, LocationPoint(31.2304, 121.4737)))
        // Differs only past the 6th decimal: still the same place.
        assertTrue(isFrequentPlace(one, LocationPoint(39.9042001, 116.4074001)))
        // One 6th-decimal step away: a different place.
        assertFalse(isFrequentPlace(one, LocationPoint(39.904201, 116.407401)))
    }

    @Test
    fun frequent_remove_dropsOnlyThatId() {
        val a = place("a", 0.0, 0.0)
        val b = place("b", 1.0, 1.0)
        val list = listOf(a, b)
        assertEquals(listOf(b), removeFrequentPlace(list, a.id))
        assertEquals(list, removeFrequentPlace(list, "nope"))
    }
}
