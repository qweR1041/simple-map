package com.simplemap.china.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * High-accuracy WGS-84 <-> GCJ-02 coordinate transformation for Mainland China.
 * Ensures GPS hardware coordinates (WGS-84) and OSRM routes align accurately
 * on domestic GCJ-02 map tiles (AutoNavi / Amap).
 */
object CoordinateTransform {

    private const val A = 6378245.0
    private const val EE = 0.00669342162296594323

    fun wgs84ToGcj02(coord: GeoCoordinate): GeoCoordinate {
        if (!ChinaBounds.isWithinChina(coord.lat, coord.lon)) return coord
        val (dLat, dLon) = delta(coord.lat, coord.lon)
        return GeoCoordinate(coord.lat + dLat, coord.lon + dLon)
    }

    /**
     * Iterative inverse GCJ-02 -> WGS-84 accurate to < 0.1 meters.
     */
    fun gcj02ToWgs84(coord: GeoCoordinate): GeoCoordinate {
        if (!ChinaBounds.isWithinChina(coord.lat, coord.lon)) return coord
        var wgsLat = coord.lat
        var wgsLon = coord.lon
        repeat(4) {
            val (dLat, dLon) = delta(wgsLat, wgsLon)
            val errLat = (wgsLat + dLat) - coord.lat
            val errLon = (wgsLon + dLon) - coord.lon
            wgsLat -= errLat
            wgsLon -= errLon
            if (abs(errLat) < 1e-7 && abs(errLon) < 1e-7) return GeoCoordinate(wgsLat, wgsLon)
        }
        return GeoCoordinate(wgsLat, wgsLon)
    }

    private fun delta(lat: Double, lon: Double): Pair<Double, Double> {
        var dLat = transformLat(lon - 105.0, lat - 35.0)
        var dLon = transformLon(lon - 105.0, lat - 35.0)
        val radLat = lat / 180.0 * PI
        var magic = sin(radLat)
        magic = 1 - EE * magic * magic
        val sqrtMagic = sqrt(magic)
        dLat = (dLat * 180.0) / ((A * (1 - EE)) / (magic * sqrtMagic) * PI)
        dLon = (dLon * 180.0) / (A / sqrtMagic * cos(radLat) * PI)
        return dLat to dLon
    }

    private fun transformLat(x: Double, y: Double): Double {
        var ret = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(y * PI) + 40.0 * sin(y / 3.0 * PI)) * 2.0 / 3.0
        ret += (160.0 * sin(y / 12.0 * PI) + 320 * sin(y * PI / 30.0)) * 2.0 / 3.0
        return ret
    }

    private fun transformLon(x: Double, y: Double): Double {
        var ret = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(x * PI) + 40.0 * sin(x / 3.0 * PI)) * 2.0 / 3.0
        ret += (150.0 * sin(x / 12.0 * PI) + 300.0 * sin(x / 30.0 * PI)) * 2.0 / 3.0
        return ret
    }
}
