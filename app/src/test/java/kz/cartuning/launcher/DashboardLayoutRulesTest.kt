package kz.cartuning.launcher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardLayoutRulesTest {
    @Test
    fun commonNineInchSixteenByNineAndSixteenByTenLayoutsUseCompactMode() {
        assertTrue(DashboardLayoutRules.isCompact(853, 480))
        assertTrue(DashboardLayoutRules.isCompact(853, 533))
        assertTrue(DashboardLayoutRules.isCompact(1024, 600))
    }

    @Test
    fun largerDisplaysCanUseExpandedMode() {
        assertFalse(DashboardLayoutRules.isCompact(1280, 800))
    }
}
