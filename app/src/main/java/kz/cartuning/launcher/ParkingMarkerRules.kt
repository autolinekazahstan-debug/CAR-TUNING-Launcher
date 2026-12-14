package kz.cartuning.launcher

import kotlin.math.ceil

internal object ParkingMarkerRules {
    const val GPS_PROVIDER = "gps"
    const val NETWORK_PROVIDER = "network"

    fun hasLocationPermission(fineGranted: Boolean, coarseGranted: Boolean): Boolean =
        fineGranted || coarseGranted

    fun selectProvider(
        fineGranted: Boolean,
        coarseGranted: Boolean,
        gpsEnabled: Boolean,
        networkEnabled: Boolean
    ): String? = when {
        fineGranted && gpsEnabled -> GPS_PROVIDER
        hasLocationPermission(fineGranted, coarseGranted) && networkEnabled -> NETWORK_PROVIDER
        else -> null
    }

    fun accuracyMeters(accuracy: Float?): Int? {
        if (accuracy == null || !accuracy.isFinite() || accuracy <= 0f) return null
        return ceil(accuracy.toDouble()).toInt().coerceAtLeast(1)
    }
}
