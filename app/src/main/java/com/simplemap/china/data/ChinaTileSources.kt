package com.simplemap.china.data

import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.XYTileSource

/**
 * Open, zero-API-key WGS-84 tile sources suitable for Mainland China.
 * All tile sources use WGS-84 Web Mercator so GPS, OSM search, and OSRM routes align cleanly.
 */
object ChinaTileSources {

    val CARTO_POSITRON: OnlineTileSourceBase = XYTileSource(
        "CartoPositron",
        4,
        19,
        256,
        ".png",
        arrayOf(
            "https://a.basemaps.cartocdn.com/light_all/",
            "https://b.basemaps.cartocdn.com/light_all/",
            "https://c.basemaps.cartocdn.com/light_all/",
            "https://d.basemaps.cartocdn.com/light_all/"
        ),
        "© OpenStreetMap contributors, © CARTO"
    )

    val CARTO_VOYAGER: OnlineTileSourceBase = XYTileSource(
        "CartoVoyager",
        4,
        19,
        256,
        ".png",
        arrayOf(
            "https://a.basemaps.cartocdn.com/rastertiles/voyager/",
            "https://b.basemaps.cartocdn.com/rastertiles/voyager/",
            "https://c.basemaps.cartocdn.com/rastertiles/voyager/",
            "https://d.basemaps.cartocdn.com/rastertiles/voyager/"
        ),
        "© OpenStreetMap contributors, © CARTO"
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

    val CARTO_DARK: OnlineTileSourceBase = XYTileSource(
        "CartoDark",
        4,
        19,
        256,
        ".png",
        arrayOf(
            "https://a.basemaps.cartocdn.com/dark_all/",
            "https://b.basemaps.cartocdn.com/dark_all/",
            "https://c.basemaps.cartocdn.com/dark_all/",
            "https://d.basemaps.cartocdn.com/dark_all/"
        ),
        "© OpenStreetMap contributors, © CARTO"
    )

    fun forStyle(style: MapLayerStyle): OnlineTileSourceBase = when (style) {
        MapLayerStyle.MINIMAL_LIGHT -> CARTO_POSITRON
        MapLayerStyle.VOYAGER -> CARTO_VOYAGER
        MapLayerStyle.OSM_STANDARD -> OSM_STANDARD
        MapLayerStyle.MINIMAL_DARK -> CARTO_DARK
    }
}
