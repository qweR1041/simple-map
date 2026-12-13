package com.simplemap.china

import com.simplemap.china.data.GeoCoordinate
import com.simplemap.china.data.ManeuverIconType
import com.simplemap.china.data.PlaceResult
import com.simplemap.china.data.RouteResult
import com.simplemap.china.data.RouteStep
import com.simplemap.china.data.TravelMode
import com.simplemap.china.navigation.NavigationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationEngineTest {

    private fun sampleRoute(): RouteResult {
        val start = GeoCoordinate(39.9000, 116.4000)
        val mid = GeoCoordinate(39.9050, 116.4000)
        val end = GeoCoordinate(39.9050, 116.4050)
        return RouteResult(
            origin = PlaceResult("o", "起点", "", start.lat, start.lon),
            destination = PlaceResult("d", "终点", "", end.lat, end.lon),
            mode = TravelMode.DRIVING,
            distanceMeters = 980.0,
            durationSeconds = 120.0,
            polyline = listOf(start, mid, end),
            steps = listOf(
                RouteStep(0, "向北出发", "测试路", 550.0, 65.0, start, ManeuverIconType.DEPART, listOf(start, mid)),
                RouteStep(1, "右转进入东街", "东街", 430.0, 55.0, mid, ManeuverIconType.RIGHT, listOf(mid, end)),
                RouteStep(2, "到达目的地", "", 0.0, 0.0, end, ManeuverIconType.ARRIVE, listOf(end))
            )
        )
    }

    @Test
    fun advancesStepsAndDetectsArrival() {
        val engine = NavigationEngine(sampleRoute())
        val init = engine.start()
        assertEquals(0, init.progress.currentStepIndex)
        assertNotNull(init.voicePrompt)

        // Move close to turn point
        val atTurn = engine.updateLocation(GeoCoordinate(39.90495, 116.4000))
        assertEquals(1, atTurn.progress.currentStepIndex)
        assertFalse(atTurn.progress.offRoute)

        // Move to destination
        val arrived = engine.updateLocation(GeoCoordinate(39.9050, 116.40495))
        assertTrue(arrived.progress.arrived)
    }

    @Test
    fun detectsOffRouteDeviation() {
        val engine = NavigationEngine(sampleRoute())
        engine.start()

        // ~300m east of the route polyline
        val off = engine.updateLocation(GeoCoordinate(39.9025, 116.4040))
        assertTrue(off.progress.offRoute)
    }
}
