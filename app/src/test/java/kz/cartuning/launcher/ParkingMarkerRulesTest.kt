package kz.cartuning.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParkingMarkerRulesTest {
    @Test
    fun permissionMustBeGrantedBeforeSelectingAnyProvider() {
        assertFalse(ParkingMarkerRules.hasLocationPermission(false, false))
        assertNull(ParkingMarkerRules.selectProvider(false, false, true, true))
    }

    @Test
    fun fineLocationPrefersGpsAndCoarseLocationUsesNetwork() {
        assertTrue(ParkingMarkerRules.hasLocationPermission(true, false))
        assertEquals(
            ParkingMarkerRules.GPS_PROVIDER,
            ParkingMarkerRules.selectProvider(true, false, true, true)
        )
        assertEquals(
            ParkingMarkerRules.NETWORK_PROVIDER,
            ParkingMarkerRules.selectProvider(false, true, true, true)
        )
    }

    @Test
    fun missingProvidersReturnNull() {
        assertNull(ParkingMarkerRules.selectProvider(true, true, false, false))
    }

    @Test
    fun accuracyIsRoundedUpAndInvalidValuesAreHidden() {
        assertEquals(13, ParkingMarkerRules.accuracyMeters(12.2f))
        assertNull(ParkingMarkerRules.accuracyMeters(-1f))
        assertNull(ParkingMarkerRules.accuracyMeters(0f))
        assertNull(ParkingMarkerRules.accuracyMeters(Float.NaN))
    }
}
