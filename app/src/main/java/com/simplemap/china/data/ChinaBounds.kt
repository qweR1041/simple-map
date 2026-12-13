package com.simplemap.china.data

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Geographic bounds and geometry helpers focused on Mainland China (WGS-84).
 */
object ChinaBounds {
    const val MIN_LAT = 18.0
    const val MAX_LAT = 53.8
    const val MIN_LON = 73.4
    const val MAX_LON = 135.2

    // Default initial camera: Beijing Tiananmen
    val DEFAULT_CENTER = GeoCoordinate(39.9042, 116.4074)
    const val DEFAULT_ZOOM = 12.0
    const val MIN_ZOOM = 4.0
    const val MAX_ZOOM = 19.0

    // Nominatim viewbox format: left,top,right,bottom (lon_min,lat_max,lon_max,lat_min)
    const val NOMINATIM_VIEWBOX = "73.4,53.8,135.2,18.0"
    const val PHOTON_BBOX = "73.4,18.0,135.2,53.8"

    fun isWithinChina(lat: Double, lon: Double): Boolean {
        return lat in MIN_LAT..MAX_LAT && lon in MIN_LON..MAX_LON
    }

    /**
     * Great-circle distance in meters using the Haversine formula.
     */
    fun distanceMeters(a: GeoCoordinate, b: GeoCoordinate): Double {
        val earthRadius = 6371000.0
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val lat1 = Math.toRadians(a.lat)
        val lat2 = Math.toRadians(b.lat)

        val h = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        return 2 * earthRadius * atan2(sqrt(h), sqrt(1 - h))
    }

    /**
     * Initial compass bearing (0..360 degrees) from point a to point b.
     */
    fun bearingDegrees(a: GeoCoordinate, b: GeoCoordinate): Float {
        val lat1 = Math.toRadians(a.lat)
        val lat2 = Math.toRadians(b.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        val deg = (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
        return deg.toFloat()
    }

    /**
     * Shortest distance in meters from point [p] to polyline [points].
     */
    fun distanceToPolylineMeters(p: GeoCoordinate, points: List<GeoCoordinate>): Double {
        if (points.isEmpty()) return Double.MAX_VALUE
        if (points.size == 1) return distanceMeters(p, points.first())

        var minDist = Double.MAX_VALUE
        for (i in 0 until points.size - 1) {
            val d = distanceToSegmentMeters(p, points[i], points[i + 1])
            if (d < minDist) minDist = d
        }
        return minDist
    }

    private fun distanceToSegmentMeters(
        p: GeoCoordinate,
        a: GeoCoordinate,
        b: GeoCoordinate
    ): Double {
        val cosLat = cos(Math.toRadians(p.lat))
        val metersPerDegLat = 111320.0
        val metersPerDegLon = 111320.0 * cosLat

        val px = (p.lon - a.lon) * metersPerDegLon
        val py = (p.lat - a.lat) * metersPerDegLat
        val bx = (b.lon - a.lon) * metersPerDegLon
        val by = (b.lat - a.lat) * metersPerDegLat

        val lenSq = bx * bx + by * by
        if (lenSq < 1e-6) return sqrt(px * px + py * py)

        val t = ((px * bx + py * by) / lenSq).coerceIn(0.0, 1.0)
        val projX = t * bx
        val projY = t * by
        val dx = px - projX
        val dy = py - projY
        return sqrt(dx * dx + dy * dy)
    }

    fun formatDistance(meters: Double): String {
        val m = meters.coerceAtLeast(0.0)
        return when {
            m < 1000.0 -> "${(m / 10.0).roundToInt() * 10} 米"
            m < 10000.0 -> String.format("%.1f 公里", m / 1000.0)
            else -> "${(m / 1000.0).roundToInt()} 公里"
        }
    }

    fun formatShortStepDistance(meters: Double): String {
        val m = meters.coerceAtLeast(0.0)
        return when {
            m < 50.0 -> "${m.roundToInt()} 米"
            m < 1000.0 -> "${(m / 10.0).roundToInt() * 10} 米"
            else -> String.format("%.1f 公里", m / 1000.0)
        }
    }

    fun formatDuration(seconds: Double): String {
        val totalMinutes = (seconds / 60.0).roundToInt().coerceAtLeast(1)
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours == 0 -> "$mins 分钟"
            mins == 0 -> "$hours 小时"
            else -> "$hours 小时 $mins 分钟"
        }
    }
}
