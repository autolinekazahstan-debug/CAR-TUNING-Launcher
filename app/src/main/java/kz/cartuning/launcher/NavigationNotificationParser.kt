package kz.cartuning.launcher

import java.util.Locale

enum class NavigationManeuver {
    LEFT, RIGHT, STRAIGHT, U_TURN, KEEP_LEFT, KEEP_RIGHT
}

data class NavigationInstruction(
    val maneuver: NavigationManeuver,
    val distanceText: String?
)

object NavigationNotificationParser {
    private val distancePattern = Regex("""\\b(\\d+(?:[.,]\\d+)?)\\s*(км|м)\\b""", RegexOption.IGNORE_CASE)

    fun parse(notificationText: String): NavigationInstruction? {
        if (notificationText.isBlank()) return null
        val normalized = notificationText.lowercase(Locale.ROOT).replace('ё', 'е')
        val maneuver = when {
            listOf("разворот", "развернитесь", "u-turn").any(normalized::contains) ->
                NavigationManeuver.U_TURN
            listOf("держитесь левее", "левее", "keep left").any(normalized::contains) ->
                NavigationManeuver.KEEP_LEFT
            listOf("держитесь правее", "правее", "keep right").any(normalized::contains) ->
                NavigationManeuver.KEEP_RIGHT
            listOf("налево", "поворот налево", "сверните налево", "turn left").any(normalized::contains) ->
                NavigationManeuver.LEFT
            listOf("направо", "поворот направо", "сверните направо", "turn right").any(normalized::contains) ->
                NavigationManeuver.RIGHT
            listOf("прямо", "продолжайте движение", "следуйте прямо", "continue straight").any(normalized::contains) ->
                NavigationManeuver.STRAIGHT
            else -> return null
        }
        val distance = distancePattern.find(notificationText)?.value
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
        return NavigationInstruction(maneuver, distance)
    }
}
