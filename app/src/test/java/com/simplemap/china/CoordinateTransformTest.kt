package com.simplemap.china

import com.simplemap.china.data.ChinaBounds
import com.simplemap.china.data.CoordinateTransform
import com.simplemap.china.data.GeoCoordinate
import org.junit.Assert.assertTrue
import org.junit.Test

class CoordinateTransformTest {

    @Test
    fun roundTripWgs84ToGcj02AndBackIsAccurate() {
        val samples = listOf(
            GeoCoordinate(39.9042, 116.4074), // Beijing
            GeoCoordinate(31.2304, 121.4737), // Shanghai
            GeoCoordinate(23.1291, 113.2644), // Guangzhou
            GeoCoordinate(30.5728, 104.0668)  // Chengdu
        )
        for (orig in samples) {
            val gcj = CoordinateTransform.wgs84ToGcj02(orig)
            val offset = ChinaBounds.distanceMeters(orig, gcj)
            assertTrue("Expected realistic China GCJ-02 offset (100m..800m), got $offset", offset in 100.0..800.0)

            val back = CoordinateTransform.gcj02ToWgs84(gcj)
            val err = ChinaBounds.distanceMeters(orig, back)
            assertTrue("Expected round-trip error < 0.5m, got $err", err < 0.5)
        }
    }
}
