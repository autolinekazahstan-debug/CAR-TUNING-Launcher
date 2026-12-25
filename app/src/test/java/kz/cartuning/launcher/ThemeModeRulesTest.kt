package kz.cartuning.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeRulesTest {
    @Test
    fun manualDayAndNightOverrideLocalTime() {
        assertTrue(ThemeModeRules.isDay(ThemeModeRules.DAY, 23))
        assertFalse(ThemeModeRules.isDay(ThemeModeRules.NIGHT, 12))
    }

    @Test
    fun autoUsesDeviceLocalHourBoundaries() {
        assertFalse(ThemeModeRules.isDay(ThemeModeRules.AUTO, 6))
        assertTrue(ThemeModeRules.isDay(ThemeModeRules.AUTO, 7))
        assertTrue(ThemeModeRules.isDay(ThemeModeRules.AUTO, 18))
        assertFalse(ThemeModeRules.isDay(ThemeModeRules.AUTO, 19))
    }

    @Test
    fun invalidModeFallsBackToAutoAndOverlayTracksAppearance() {
        assertEquals(ThemeModeRules.AUTO, ThemeModeRules.normalize("broken"))
        assertEquals(24, ThemeModeRules.overlayAlpha(ThemeModeRules.DAY, 2))
        assertEquals(72, ThemeModeRules.overlayAlpha(ThemeModeRules.NIGHT, 14))
    }
}
