package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Nominatim request + response parsing, pinned without network. */
class NominatimTest {

    @Test
    fun searchUrlEncodesQuery() {
        assertEquals(
            "https://nominatim.openstreetmap.org/search?format=json&limit=5&q=%E5%8C%97%E4%BA%AC",
            buildSearchUrl("北京")
        )
    }

    @Test
    fun parseSearchResultsReadsNameAndPoint() {
        val json = """[{"display_name":"Beijing, China","name":"Beijing","lat":"39.9042","lon":"116.4074"}]"""
        val results = parseSearchResults(json)
        assertEquals(1, results.size)
        assertEquals("Beijing", results[0].name)
        assertEquals(39.9042, results[0].point.latitude, 0.0001)
        assertEquals(116.4074, results[0].point.longitude, 0.0001)
    }

    @Test
    fun parseSearchResultsSkipsBadPoints() {
        val json = """[{"display_name":"Nowhere","lat":"999","lon":"0"},{"display_name":"Beijing","lat":"39.9","lon":"116.4"}]"""
        val results = parseSearchResults(json)
        assertEquals(1, results.size)
        assertTrue(results[0].name.isNotEmpty())
    }
}
