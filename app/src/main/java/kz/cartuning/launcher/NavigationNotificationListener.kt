package kz.cartuning.launcher

import android.app.Notification
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class NavigationNotificationListener : NotificationListenerService() {
    companion object {
        const val ACTION_NAVIGATION_HUD_UPDATED = "kz.cartuning.launcher.NAVIGATION_HUD_UPDATED"
    }

    private val preferences by lazy { getSharedPreferences("launcher_prefs", MODE_PRIVATE) }

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeNotifications?.forEach(::handleNotification)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        handleNotification(sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        clearIfCurrent(sbn.key)
    }

    private fun handleNotification(sbn: StatusBarNotification) {
        val sourcePackage = sbn.packageName.lowercase()
        if (!sourcePackage.contains("2gis") && !sourcePackage.contains("dublgis")) return

        val extras = sbn.notification.extras ?: return
        val parts = mutableListOf<String>()
        listOf(
            Notification.EXTRA_TITLE,
            Notification.EXTRA_TEXT,
            Notification.EXTRA_BIG_TEXT,
            Notification.EXTRA_SUB_TEXT,
            Notification.EXTRA_INFO_TEXT
        ).forEach { key ->
            extras.getCharSequence(key)?.toString()?.takeIf { it.isNotBlank() }?.let(parts::add)
        }
        extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.map { it.toString() }
            ?.filter { it.isNotBlank() }
            ?.let(parts::addAll)

        val instruction = NavigationNotificationParser.parse(parts.distinct().joinToString(" · "))
        if (instruction == null) {
            clearIfCurrent(sbn.key)
            return
        }

        preferences.edit()
            .putBoolean("nav_hud_active", true)
            .putString("nav_hud_maneuver", instruction.maneuver.name)
            .putString("nav_hud_distance", instruction.distanceText.orEmpty())
            .putString("nav_hud_notification_key", sbn.key)
            .apply()
        sendBroadcast(Intent(ACTION_NAVIGATION_HUD_UPDATED).setPackage(packageName))
    }

    private fun clearIfCurrent(notificationKey: String) {
        if (preferences.getString("nav_hud_notification_key", null) != notificationKey) return
        preferences.edit()
            .putBoolean("nav_hud_active", false)
            .remove("nav_hud_maneuver")
            .remove("nav_hud_distance")
            .remove("nav_hud_notification_key")
            .apply()
        sendBroadcast(Intent(ACTION_NAVIGATION_HUD_UPDATED).setPackage(packageName))
    }
}
