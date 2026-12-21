package kz.cartuning.launcher

import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.Locale

class NavigationNotificationListener : NotificationListenerService() {
    companion object {
        const val ACTION_NAVIGATION_HUD_UPDATED = "kz.cartuning.launcher.NAVIGATION_HUD_UPDATED"
    }

    private val preferences by lazy { getSharedPreferences("launcher_prefs", MODE_PRIVATE) }

    override fun onListenerConnected() {
        super.onListenerConnected()
        // Rebuild the HUD from live notifications instead of trusting persisted state.
        clearHud()
        activeNotifications.orEmpty().forEach(::handleNotification)
    }

    override fun onListenerDisconnected() {
        clearHud()
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        handleNotification(sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (preferences.getString("nav_hud_notification_key", null) != sbn.key) return

        // 2GIS can replace one navigation notification with another. Keep the HUD
        // alive when a different active 2GIS notification still contains guidance.
        val replacement = try {
            activeNotifications.orEmpty().firstOrNull { candidate ->
                isNavigationPackage(candidate.packageName) &&
                    NavigationNotificationParser.parse(notificationText(candidate)) != null
            }
        } catch (_: RuntimeException) {
            // The listener can be disconnected while Android is dispatching a removal callback.
            null
        }

        if (replacement != null) {
            handleNotification(replacement)
        } else {
            clearHud()
        }
    }

    private fun isNavigationPackage(packageName: String): Boolean {
        val sourcePackage = packageName.lowercase(Locale.ROOT)
        return sourcePackage.contains("2gis") || sourcePackage.contains("dublgis")
    }

    private fun notificationText(sbn: StatusBarNotification): String {
        val extras = sbn.notification.extras ?: return ""
        val parts = mutableListOf<String>()
        listOf(
            android.app.Notification.EXTRA_TITLE,
            android.app.Notification.EXTRA_TEXT,
            android.app.Notification.EXTRA_BIG_TEXT,
            android.app.Notification.EXTRA_SUB_TEXT,
            android.app.Notification.EXTRA_INFO_TEXT
        ).forEach { key ->
            extras.getCharSequence(key)?.toString()?.takeIf { it.isNotBlank() }?.let(parts::add)
        }
        extras.getCharSequenceArray(android.app.Notification.EXTRA_TEXT_LINES)
            ?.map { it.toString() }
            ?.filter { it.isNotBlank() }
            ?.let(parts::addAll)
        return parts.distinct().joinToString(" · ")
    }

    private fun handleNotification(sbn: StatusBarNotification) {
        if (!isNavigationPackage(sbn.packageName)) return
        val instruction = NavigationNotificationParser.parse(notificationText(sbn))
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
        notifyHudChanged()
    }

    private fun clearIfCurrent(notificationKey: String) {
        if (preferences.getString("nav_hud_notification_key", null) == notificationKey) {
            clearHud()
        }
    }

    private fun clearHud() {
        val wasActive = preferences.getBoolean("nav_hud_active", false) ||
            preferences.contains("nav_hud_notification_key")
        preferences.edit()
            .putBoolean("nav_hud_active", false)
            .remove("nav_hud_maneuver")
            .remove("nav_hud_distance")
            .remove("nav_hud_notification_key")
            .apply()
        if (wasActive) notifyHudChanged()
    }

    private fun notifyHudChanged() {
        sendBroadcast(Intent(ACTION_NAVIGATION_HUD_UPDATED).setPackage(packageName))
    }
}
