package com.simplemap.china.data

import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.MapTileIndex

/**
 * Verified, zero-API-key WGS-84 tile sources for Mainland China.
 * All layers use WGS-84 Web Mercator so GPS, OSM search, and OSRM routes align without offset.
 */
object ChinaTileSources {

    /**
     * ArcGIS REST tile source uses /{z}/{y}/{x} ordering instead of /{z}/{x}/{y}.
     */
    private class ArcGisTileSource(
        name: String,
        minZoom: Int,
        maxZoom: Int,
        baseUrls: Array<String>,
        copyright: String
    ) : OnlineTileSourceBase(name, minZoom, maxZoom, 256, ".jpg", baseUrls, copyright) {
        override fun getTileURLString(pMapTileIndex: Long): String {
            val z = MapTileIndex.getZoom(pMapTileIndex)
            val y = MapTileIndex.getY(pMapTileIndex)
            val x = MapTileIndex.getX(pMapTileIndex)
            return "${baseUrl}$z/$y/$x"
        }
    }

    val ESRI_STREET: OnlineTileSourceBase = ArcGisTileSource(
        name = "EsriWorldStreet",
        minZoom = 4,
        maxZoom = 18,
        baseUrls = arrayOf(
            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/"
        ),
        copyright = "Tiles © Esri"
    )

    val OSM_STANDARD: OnlineTileSourceBase = XYTileSource(
        "OSMStandard",
        4,
        19,
        256,
        ".png",
        arrayOf("https://tile.openstreetmap.org/"),
        "© OpenStreetMap contributors"
    )

    val ESRI_LIGHT_GRAY: OnlineTileSourceBase = ArcGisTileSource(
        name = "EsriLightGray",
        minZoom = 4,
        maxZoom = 16,
        baseUrls = arrayOf(
            "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Light_Gray_Base/MapServer/tile/"
        ),
        copyright = "Tiles © Esri"
    )

    val ESRI_DARK_GRAY: OnlineTileSourceBase = ArcGisTileSource(
        name = "EsriDarkGray",
        minZoom = 4,
        maxZoom = 16,
        baseUrls = arrayOf(
            "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/"
        ),
        copyright = "Tiles © Esri"
    )

    val ESRI_SATELLITE: OnlineTileSourceBase = ArcGisTileSource(
        name = "EsriWorldImagery",
        minZoom = 4,
        maxZoom = 18,
        baseUrls = arrayOf(
            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/"
        ),
        copyright = "Tiles © Esri"
    )

    fun forStyle(style: MapLayerStyle): OnlineTileSourceBase = when (style) {
        MapLayerStyle.ESRI_STREET -> ESRI_STREET
        MapLayerStyle.OSM_STANDARD -> OSM_STANDARD
        MapLayerStyle.ESRI_LIGHT_GRAY -> ESRI_LIGHT_GRAY
        MapLayerStyle.ESRI_DARK_GRAY -> ESRI_DARK_GRAY
        MapLayerStyle.ESRI_SATELLITE -> ESRI_SATELLITE
    }
}
