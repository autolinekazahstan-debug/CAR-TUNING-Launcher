package kz.cartuning.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardProfilesTest {
    @Test
    fun unknownAndNullProfilesFallBackToCity() {
        assertEquals(DashboardProfiles.CITY, DashboardProfiles.normalize(null))
        assertEquals(DashboardProfiles.CITY, DashboardProfiles.normalize("unknown"))
    }

    @Test
    fun allApprovedProfilesHaveDistinctStorageKeys() {
        val keys = DashboardProfiles.ALL.flatMap { profile ->
            listOf(
                DashboardProfiles.tilesKey(profile),
                DashboardProfiles.panelsKey(profile),
                DashboardProfiles.playerKey(profile),
                DashboardProfiles.mediaWidgetKey(profile)
            )
        }
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun mediaWidgetIsVisibleByDefaultForEveryProfile() {
        assertTrue(DashboardProfiles.ALL.all { DashboardProfiles.defaultMediaWidgetVisible() })
    }

    @Test
    fun approvedProfileIdsAreStable() {
        assertEquals(listOf("city", "highway", "media"), DashboardProfiles.ALL)
        assertTrue(DashboardProfiles.ALL.contains(DashboardProfiles.normalize("media")))
    }
}
