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
    private val distancePattern = Regex("""\b(\d+(?:[.,]\d+)?)\s*(км|м)\b""", RegexOption.IGNORE_CASE)

    private val maneuverPhrases = listOf(
        NavigationManeuver.U_TURN to listOf(
            "разворот", "развернитесь", "кері бұрылыңыз", "кері айналыңыз", "u-turn"
        ),
        NavigationManeuver.KEEP_LEFT to listOf(
            "держитесь левее", "левее", "сол жақпен жүріңіз", "сол жаққа қарай жүріңіз", "keep left"
        ),
        NavigationManeuver.KEEP_RIGHT to listOf(
            "держитесь правее", "правее", "оң жақпен жүріңіз", "оң жаққа қарай жүріңіз", "keep right"
        ),
        NavigationManeuver.LEFT to listOf(
            "налево", "поворот налево", "сверните налево", "солға бұрылыңыз", "солға бұрылыңыз"
                .replace("солға бұрылыңыз", "солға бұрылыңыз"),
            "turn left"
        ),
        NavigationManeuver.RIGHT to listOf(
            "направо", "поворот направо", "сверните направо", "оңға бұрылыңыз", "turn right"
        ),
        NavigationManeuver.STRAIGHT to listOf(
            "прямо", "продолжайте движение", "следуйте прямо",
            "тура жүріңіз", "түзу жүріңіз", "continue straight"
        )
    )

    fun parse(notificationText: String): NavigationInstruction? {
        if (notificationText.isBlank()) return null
        val normalized = notificationText.lowercase(Locale.ROOT).replace('ё', 'е')
        val maneuver = maneuverPhrases.firstNotNullOfOrNull { (candidate, phrases) ->
            candidate.takeIf { maneuverPhrase -> phrases.any(normalized::contains) }
        } ?: return null

        val distance = distancePattern.find(notificationText)?.value
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
        return NavigationInstruction(maneuver, distance)
    }
}
