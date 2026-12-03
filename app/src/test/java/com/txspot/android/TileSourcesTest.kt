package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Esri tile URL layout is z/y/x with no extension — the
 * opposite of OSM's z/x/y.png. Pin it, or satellite tiles 404. */
class TileSourcesTest {

    @Test
    fun esriTileUrlIsZYXWithoutExtension() {
        assertEquals(
            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/12/654/1234",
            esriTileUrl(12, 1234, 654)
        )
    }
}
