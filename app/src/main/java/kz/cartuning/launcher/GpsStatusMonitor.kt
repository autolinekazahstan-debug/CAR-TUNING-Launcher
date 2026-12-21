package kz.cartuning.launcher

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.LocationManager
import android.os.Handler
import android.os.Looper

internal enum class GpsStatusState {
    NO_PERMISSION,
    GPS_DISABLED,
    UNAVAILABLE,
    WAITING,
    SATELLITES
}

internal data class GpsStatusSnapshot(
    val state: GpsStatusState,
    val visible: Int = 0,
    val usedInFix: Int = 0
)

internal class GpsStatusMonitor(
    context: Context,
    private val onUpdate: (GpsStatusSnapshot) -> Unit
) {
    private val appContext = context.applicationContext
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val handler = Handler(Looper.getMainLooper())

    private val callback = object : GnssStatus.Callback() {
        override fun onStarted() {
            onUpdate(GpsStatusSnapshot(GpsStatusState.WAITING))
        }

        override fun onStopped() {
            onUpdate(GpsStatusSnapshot(GpsStatusState.GPS_DISABLED))
        }

        override fun onSatelliteStatusChanged(status: GnssStatus) {
            var used = 0
            for (index in 0 until status.satelliteCount) {
                if (status.usedInFix(index)) used++
            }
            onUpdate(
                GpsStatusSnapshot(
                    state = GpsStatusState.SATELLITES,
                    visible = status.satelliteCount,
                    usedInFix = used
                )
            )
        }
    }

    private var registered = false

    fun start() {
        stop()
        val fineGranted = appContext.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarseGranted = appContext.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!fineGranted && !coarseGranted) {
            onUpdate(GpsStatusSnapshot(GpsStatusState.NO_PERMISSION))
            return
        }
        val enabled = try {
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        } catch (_: Exception) {
            false
        }
        if (!enabled) {
            onUpdate(GpsStatusSnapshot(GpsStatusState.GPS_DISABLED))
            return
        }
        onUpdate(GpsStatusSnapshot(GpsStatusState.WAITING))
        try {
            registered = locationManager.registerGnssStatusCallback(callback, handler)
            if (!registered) onUpdate(GpsStatusSnapshot(GpsStatusState.UNAVAILABLE))
        } catch (_: SecurityException) {
            onUpdate(GpsStatusSnapshot(GpsStatusState.NO_PERMISSION))
        } catch (_: Exception) {
            onUpdate(GpsStatusSnapshot(GpsStatusState.UNAVAILABLE))
        }
    }

    fun stop() {
        if (registered) {
            try {
                locationManager.unregisterGnssStatusCallback(callback)
            } catch (_: Exception) {
                // The provider may have disappeared while the activity was paused.
            }
            registered = false
        }
    }
}
