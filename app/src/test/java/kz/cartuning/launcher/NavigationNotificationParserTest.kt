package kz.cartuning.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NavigationNotificationParserTest {
    @Test
    fun parsesLeftTurnAndMetricDistance() {
        val result = NavigationNotificationParser.parse("Через 300 м поверните налево")
        assertEquals(NavigationManeuver.LEFT, result?.maneuver)
        assertEquals("300 м", result?.distanceText)
    }

    @Test
    fun parsesRightTurnAndKilometres() {
        val result = NavigationNotificationParser.parse("Через 1,2 км поверните направо")
        assertEquals(NavigationManeuver.RIGHT, result?.maneuver)
        assertEquals("1,2 км", result?.distanceText)
    }

    @Test
    fun parsesStraightAndUTurnInstructions() {
        assertEquals(
            NavigationManeuver.STRAIGHT,
            NavigationNotificationParser.parse("Продолжайте движение прямо")?.maneuver
        )
        assertEquals(
            NavigationManeuver.U_TURN,
            NavigationNotificationParser.parse("Выполните разворот")?.maneuver
        )
    }

    @Test
    fun parsesKeepLeftAndKeepRightInstructions() {
        assertEquals(
            NavigationManeuver.KEEP_LEFT,
            NavigationNotificationParser.parse("Держитесь левее")?.maneuver
        )
        assertEquals(
            NavigationManeuver.KEEP_RIGHT,
            NavigationNotificationParser.parse("Держитесь правее")?.maneuver
        )
    }

    @Test
    fun ignoresUnrelatedOrAmbiguousNotifications() {
        assertNull(NavigationNotificationParser.parse("Вы прибыли в пункт назначения"))
        assertNull(NavigationNotificationParser.parse(""))
        assertNull(NavigationNotificationParser.parse("Пробки 4 балла"))
    }
}
