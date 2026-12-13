package com.simplemap.china

import com.simplemap.china.data.ManeuverIconType
import com.simplemap.china.data.ManeuverTranslator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ManeuverTranslatorTest {

    @Test
    fun translatesTurnLeftWithRoadName() {
        val result = ManeuverTranslator.translate("turn", "left", "长安街")
        assertEquals("左转进入长安街", result.text)
        assertEquals(ManeuverIconType.LEFT, result.iconType)
    }

    @Test
    fun translatesRoundaboutWithExit() {
        val result = ManeuverTranslator.translate("roundabout", "right", "二环路", exitNumber = 2)
        assertTrue(result.text.contains("第2出口"))
        assertTrue(result.text.contains("二环路"))
        assertEquals(ManeuverIconType.ROUNDABOUT, result.iconType)
    }

    @Test
    fun translatesArrival() {
        val result = ManeuverTranslator.translate("arrive", "right", "")
        assertEquals("到达目的地，目的地在右侧", result.text)
        assertEquals(ManeuverIconType.ARRIVE, result.iconType)
    }
}
