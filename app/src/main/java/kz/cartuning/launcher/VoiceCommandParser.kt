package kz.cartuning.launcher

import java.util.Locale

internal enum class VoiceLanguage { RU, KK }

internal enum class VoiceCommand {
    HOME,
    NAVIGATION,
    MUSIC,
    NEXT_TRACK,
    PREVIOUS_TRACK,
    PLAY_PAUSE,
    PHONE,
    SETTINGS,
    SAVE_PARKING,
    SHOW_PARKING,
    SPLIT_SCREEN,
    CANCEL,
    UNKNOWN
}

internal object VoiceCommandParser {
    private data class Rule(val command: VoiceCommand, val phrases: List<String>)

    private val rules = mapOf(
        VoiceLanguage.RU to listOf(
            Rule(VoiceCommand.NAVIGATION, listOf("открой навигатор", "открой карты", "навигация", "карты")),
            Rule(VoiceCommand.PREVIOUS_TRACK, listOf("предыдущая песня", "предыдущий трек", "назад песня")),
            Rule(VoiceCommand.NEXT_TRACK, listOf("следующая песня", "следующий трек", "дальше")),
            Rule(VoiceCommand.SAVE_PARKING, listOf("сохрани парковку", "сохранить парковку", "запомни парковку")),
            Rule(VoiceCommand.SHOW_PARKING, listOf("покажи парковку", "где машина", "найди машину")),
            Rule(VoiceCommand.PLAY_PAUSE, listOf("продолжи музыку", "воспроизведи", "пауза", "играй")),
            Rule(VoiceCommand.SPLIT_SCREEN, listOf("раздели экран", "разделение экрана")),
            Rule(VoiceCommand.SETTINGS, listOf("открой настройки", "настройки")),
            Rule(VoiceCommand.PHONE, listOf("открой телефон", "телефон", "позвони")),
            Rule(VoiceCommand.MUSIC, listOf("открой музыку", "музыкальный плеер", "музыка")),
            Rule(VoiceCommand.HOME, listOf("на главный экран", "главный экран", "домой")),
            Rule(VoiceCommand.CANCEL, listOf("отмена", "отмени", "стоп голос"))
        ),
        VoiceLanguage.KK to listOf(
            Rule(VoiceCommand.NAVIGATION, listOf("навигаторды аш", "картаны аш", "навигация")),
            Rule(VoiceCommand.PREVIOUS_TRACK, listOf("алдыңғы ән", "алдыңғы трек")),
            Rule(VoiceCommand.NEXT_TRACK, listOf("келесі ән", "келесі трек")),
            Rule(VoiceCommand.SAVE_PARKING, listOf("тұрақ орнын сақта", "тұрақты сақта")),
            Rule(VoiceCommand.SHOW_PARKING, listOf("тұрақты көрсет", "көлікті көрсет")),
            Rule(VoiceCommand.PLAY_PAUSE, listOf("жалғастыр", "ойнат", "кідіріс")),
            Rule(VoiceCommand.SPLIT_SCREEN, listOf("экранды бөл")),
            Rule(VoiceCommand.SETTINGS, listOf("баптауларды аш", "баптаулар")),
            Rule(VoiceCommand.PHONE, listOf("телефонды аш", "телефон")),
            Rule(VoiceCommand.MUSIC, listOf("музыканы аш", "музыка")),
            Rule(VoiceCommand.HOME, listOf("басты экран", "басты бет", "үйге")),
            Rule(VoiceCommand.CANCEL, listOf("болдырма", "тоқтат"))
        )
    )

    fun parse(transcript: String, language: VoiceLanguage): VoiceCommand {
        val normalized = normalize(transcript)
        if (normalized.isBlank()) return VoiceCommand.UNKNOWN
        return rules.getValue(language)
            .flatMap { rule -> rule.phrases.map { phrase -> phrase to rule.command } }
            .sortedByDescending { it.first.length }
            .firstOrNull { (phrase, _) ->
                normalized == phrase ||
                    normalized.startsWith("$phrase ") ||
                    normalized.endsWith(" $phrase") ||
                    normalized.contains(" $phrase ")
            }?.second ?: VoiceCommand.UNKNOWN
    }

    fun grammarPhrases(language: VoiceLanguage): List<String> =
        rules.getValue(language).flatMap { it.phrases }.distinct().sortedBy { it.length } + "[unk]"

    private fun normalize(value: String): String =
        value.lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
