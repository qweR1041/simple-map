package com.simplemap.china.data

import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.MapTileIndex

/**
 * Mainland China direct-access (no proxy, no API key) tile sources via AutoNavi / Amap public CDN.
 * Uses GCJ-02 projection; OsmMapCanvas automatically transforms WGS-84 <-> GCJ-02.
 */
object ChinaTileSources {

    private class AmapTileSource(
        name: String,
        minZoom: Int,
        maxZoom: Int,
        private val urlTemplateSuffix: String,
        baseUrls: Array<String>
    ) : OnlineTileSourceBase(name, minZoom, maxZoom, 256, ".png", baseUrls, "© 高德地图") {
        override fun getTileURLString(pMapTileIndex: Long): String {
            val z = MapTileIndex.getZoom(pMapTileIndex)
            val x = MapTileIndex.getX(pMapTileIndex)
            val y = MapTileIndex.getY(pMapTileIndex)
            return "${baseUrl}${urlTemplateSuffix}&x=$x&y=$y&z=$z"
        }
    }

    val AMAP_STANDARD: OnlineTileSourceBase = AmapTileSource(
        name = "AmapStandard",
        minZoom = 3,
        maxZoom = 18,
        urlTemplateSuffix = "appmaptile?lang=zh_cn&size=1&scale=1&style=8",
        baseUrls = arrayOf(
            "https://webrd01.is.autonavi.com/",
            "https://webrd02.is.autonavi.com/",
            "https://webrd03.is.autonavi.com/",
            "https://webrd04.is.autonavi.com/"
        )
    )

    val AMAP_DETAIL: OnlineTileSourceBase = AmapTileSource(
        name = "AmapDetail",
        minZoom = 3,
        maxZoom = 18,
        urlTemplateSuffix = "appmaptile?lang=zh_cn&size=1&scale=1&style=7",
        baseUrls = arrayOf(
            "https://wprd01.is.autonavi.com/",
            "https://wprd02.is.autonavi.com/",
            "https://wprd03.is.autonavi.com/",
            "https://wprd04.is.autonavi.com/"
        )
    )

    val AMAP_SATELLITE: OnlineTileSourceBase = AmapTileSource(
        name = "AmapSatellite",
        minZoom = 3,
        maxZoom = 18,
        urlTemplateSuffix = "appmaptile?style=6",
        baseUrls = arrayOf(
            "https://webst01.is.autonavi.com/",
            "https://webst02.is.autonavi.com/",
            "https://webst03.is.autonavi.com/",
            "https://webst04.is.autonavi.com/"
        )
    )

    fun forStyle(style: MapLayerStyle): OnlineTileSourceBase = when (style) {
        MapLayerStyle.AMAP_STANDARD, MapLayerStyle.AMAP_DARK -> AMAP_STANDARD
        MapLayerStyle.AMAP_DETAIL -> AMAP_DETAIL
        MapLayerStyle.AMAP_SATELLITE -> AMAP_SATELLITE
    }
}
