package com.txspot.android

import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.MapTile

/**
 * Tile sources. Standard is OpenStreetMap (MAPNIK, no key);
 * satellite is Esri World Imagery (no key).
 *
 * Esri's tile URL is .../tile/{z}/{y}/{x} with no file
 * extension — the opposite order from OSM's {z}/{x}/{y}.png —
 * so it needs its own tile source that builds the URL by hand
 * instead of the default XYTileSource layout.
 */
fun esriTileUrl(zoom: Int, x: Int, y: Int): String =
    "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$zoom/$y/$x"

class EsriTileSource : OnlineTileSourceBase(
    "EsriWorldImagery", 0, 19, 256, "",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/")
) {
    override fun getTileURLString(tile: MapTile): String =
        esriTileUrl(tile.zoomLevel, tile.x, tile.y)
}

fun tileSourceFor(layer: String): OnlineTileSourceBase =
    if (layer == Prefs.LAYER_ESRI) EsriTileSource() else TileSourceFactory.MAPNIK
