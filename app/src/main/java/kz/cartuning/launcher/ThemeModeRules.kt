package kz.cartuning.launcher

internal object ThemeModeRules {
    const val AUTO = "auto"
    const val DAY = "day"
    const val NIGHT = "night"

    fun normalize(mode: String?): String =
        mode?.takeIf { it == AUTO || it == DAY || it == NIGHT } ?: AUTO

    fun isDay(mode: String?, hourOfDay: Int): Boolean = when (normalize(mode)) {
        DAY -> true
        NIGHT -> false
        else -> hourOfDay in 7..18
    }

    fun overlayAlpha(mode: String?, hourOfDay: Int): Int =
        if (isDay(mode, hourOfDay)) 24 else 72
}
