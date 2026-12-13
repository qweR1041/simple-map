package com.simplemap.china

import com.simplemap.china.data.ChinaBounds
import com.simplemap.china.data.GeoCoordinate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChinaBoundsTest {

    @Test
    fun mainlandCitiesAreWithinChinaBounds() {
        assertTrue(ChinaBounds.isWithinChina(39.9042, 116.4074)) // Beijing
        assertTrue(ChinaBounds.isWithinChina(31.2304, 121.4737)) // Shanghai
        assertTrue(ChinaBounds.isWithinChina(23.1291, 113.2644)) // Guangzhou
        assertTrue(ChinaBounds.isWithinChina(43.8256, 87.6168))  // Urumqi
        assertFalse(ChinaBounds.isWithinChina(35.6762, 139.6503)) // Tokyo
        assertFalse(ChinaBounds.isWithinChina(37.7749, -122.4194)) // San Francisco
    }

    @Test
    fun haversineDistanceIsAccurate() {
        val tiananmen = GeoCoordinate(39.9055, 116.3976)
        val forbiddenCity = GeoCoordinate(39.9163, 116.3972)
        val dist = ChinaBounds.distanceMeters(tiananmen, forbiddenCity)
        assertTrue("Expected ~1200m, got $dist", dist in 1100.0..1300.0)
    }

    @Test
    fun distanceFormattingWorks() {
        assertEquals("250 米", ChinaBounds.formatDistance(252.0))
        assertEquals("2.4 公里", ChinaBounds.formatDistance(2410.0))
        assertEquals("15 公里", ChinaBounds.formatDistance(15200.0))
    }

    @Test
    fun durationFormattingWorks() {
        assertEquals("1 分钟", ChinaBounds.formatDuration(20.0))
        assertEquals("18 分钟", ChinaBounds.formatDuration(1080.0))
        assertEquals("1 小时 25 分钟", ChinaBounds.formatDuration(5100.0))
    }
}
