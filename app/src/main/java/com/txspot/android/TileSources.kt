package com.txspot.android

import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.MapTileIndex

/**
 * Tile sources. Standard is OpenStreetMap (MAPNIK, no key);
 * satellite is Esri World Imagery (no key).
 *
 * Esri's tile URL is .../tile/{z}/{y}/{x} with no file
 * extension — the opposite order from OSM's {z}/{x}/{y}.png —
 * so it needs its own tile source that builds the URL by hand
 * instead of the default XYTileSource layout.
 *
 * osmdroid 6 dropped the MapTile class: getTileURLString now
 * takes a packed long tile index, decoded with MapTileIndex.
 */
fun esriTileUrl(zoom: Int, x: Int, y: Int): String =
    "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$zoom/$y/$x"

class EsriTileSource : OnlineTileSourceBase(
    "EsriWorldImagery", 0, 19, 256, "",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/")
) {
    override fun getTileURLString(tileIndex: Long): String =
        esriTileUrl(MapTileIndex.getZoom(tileIndex), MapTileIndex.getX(tileIndex), MapTileIndex.getY(tileIndex))
}

fun tileSourceFor(layer: String): OnlineTileSourceBase =
    if (layer == Prefs.LAYER_ESRI) EsriTileSource() else TileSourceFactory.MAPNIK
